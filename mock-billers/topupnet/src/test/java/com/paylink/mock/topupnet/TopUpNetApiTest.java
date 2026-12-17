package com.paylink.mock.topupnet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.sun.net.httpserver.HttpServer;

/** Runs a tiny HTTP server as "PayLink" and checks the callbacks TopUpNet really sends to it. */
@SpringBootTest(properties = {
        "topupnet.callback-delay-ms=100",
        "topupnet.duplicate-gap-ms=100",
        "topupnet.callback-retry-delay-ms=100",
        "topupnet.callback-max-attempts=3",
        "topupnet.callback-token=test-token"})
@AutoConfigureMockMvc
class TopUpNetApiTest {

    private static final long WAIT_MS = 5000;
    private static final List<Received> CALLBACKS = new CopyOnWriteArrayList<>();
    private static final AtomicInteger FAILURES_TO_SIMULATE = new AtomicInteger();
    private static HttpServer payLink;

    @Autowired
    private MockMvc mvc;

    /** One callback as "PayLink" received it. */
    record Received(String body, String token) {
    }

    @BeforeAll
    static void startPayLink() throws IOException {
        payLink = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        payLink.createContext("/api/v1/callbacks/topupnet", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int status = FAILURES_TO_SIMULATE.getAndUpdate(n -> Math.max(0, n - 1)) > 0 ? 503 : 200;
            if (status == 200) {
                CALLBACKS.add(new Received(body, exchange.getRequestHeaders().getFirst("X-TopUpNet-Token")));
            }
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        payLink.start();
    }

    @AfterAll
    static void stopPayLink() {
        payLink.stop(0);
    }

    @DynamicPropertySource
    static void callbackUrl(DynamicPropertyRegistry registry) {
        registry.add("topupnet.default-callback-url",
                () -> "http://127.0.0.1:" + payLink.getAddress().getPort() + "/api/v1/callbacks/topupnet");
    }

    @BeforeEach
    void reset() throws Exception {
        mvc.perform(post("/admin/reset")).andExpect(status().isNoContent());
        CALLBACKS.clear();
        FAILURES_TO_SIMULATE.set(0);
    }

    @Test
    void topUpIsAcceptedThenSuccessArrivesByCallback() throws Exception {
        topUp("PL-4001", "01012345678", "50.00")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.transactionId").value("TUN-000001"));

        waitForCallbacks(1);
        assertThat(CALLBACKS.getFirst().body()).contains("\"requestId\":\"PL-4001\"", "\"status\":\"SUCCESS\"");
        assertThat(CALLBACKS.getFirst().token()).isEqualTo("test-token");
        mvc.perform(get("/api/topups/PL-4001")).andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void failedOutcomeIsReportedWithAFailureCode() throws Exception {
        callbacks("{\"outcome\":\"FAILED\"}");

        topUp("PL-4002", "01112345678", "20.00").andExpect(status().isAccepted());

        waitForCallbacks(1);
        assertThat(CALLBACKS.getFirst().body()).contains("\"status\":\"FAILED\"",
                "\"failureCode\":\"NUMBER_NOT_ELIGIBLE\"");
    }

    @Test
    void duplicateModeSendsTheSameCallbackTwice() throws Exception {
        callbacks("{\"duplicate\":true}");

        topUp("PL-4003", "01212345678", "30.00").andExpect(status().isAccepted());

        waitForCallbacks(2);
        assertThat(CALLBACKS).hasSize(2);
        assertThat(CALLBACKS.get(0).body()).isEqualTo(CALLBACKS.get(1).body());
    }

    @Test
    void callbackIsRetriedWhenPayLinkDoesNotAnswer2xx() throws Exception {
        FAILURES_TO_SIMULATE.set(2);

        topUp("PL-4004", "01512345678", "40.00").andExpect(status().isAccepted());

        waitForCallbacks(1);
        assertThat(CALLBACKS).hasSize(1);
    }

    @Test
    void suppressedCallbackIsNeverSentButStatusCanBeQueried() throws Exception {
        callbacks("{\"suppress\":true}");

        topUp("PL-4005", "01012345678", "15.00").andExpect(status().isAccepted());

        TimeUnit.MILLISECONDS.sleep(600);
        assertThat(CALLBACKS).isEmpty();
        mvc.perform(get("/api/topups/PL-4005")).andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void repeatedRequestIdIsNotToppedUpTwice() throws Exception {
        topUp("PL-4006", "01012345678", "10.00").andExpect(status().isAccepted());
        topUp("PL-4006", "01012345678", "10.00")
                .andExpect(jsonPath("$.transactionId").value("TUN-000001"));

        waitForCallbacks(1);
        TimeUnit.MILLISECONDS.sleep(400);
        assertThat(CALLBACKS).hasSize(1);
    }

    @Test
    void invalidNumberIsRejectedAtOnce() throws Exception {
        topUp("PL-4007", "0201234", "10.00")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MSISDN"));
    }

    @Test
    void refuseModeRejectsWithoutACallback() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mode\":\"REFUSE\",\"errorCode\":\"OPERATOR_BARRED\"}"));

        topUp("PL-4008", "01012345678", "10.00")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.failureCode").value("OPERATOR_BARRED"));

        TimeUnit.MILLISECONDS.sleep(400);
        assertThat(CALLBACKS).isEmpty();
    }

    private ResultActions topUp(String requestId, String msisdn, String amount) throws Exception {
        String body = "{\"requestId\":\"" + requestId + "\",\"msisdn\":\"" + msisdn + "\",\"amount\":" + amount + "}";
        return mvc.perform(post("/api/topups").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void callbacks(String json) throws Exception {
        mvc.perform(put("/admin/callbacks").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
    }

    private static void waitForCallbacks(int count) throws InterruptedException {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (CALLBACKS.size() < count && System.currentTimeMillis() < deadline) {
            TimeUnit.MILLISECONDS.sleep(20);
        }
        assertThat(CALLBACKS).hasSizeGreaterThanOrEqualTo(count);
    }
}
