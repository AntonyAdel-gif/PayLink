package com.paylink.billerintegration.topupnet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.paylink.billerintegration.StubBiller;
import com.paylink.billerintegration.TestProperties;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.out.biller.BillInquiryException;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerOutcome;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

class TopUpNetAdapterTest {

    private static final BillerPaymentRequest TOP_UP = new BillerPaymentRequest("PL-4001", "TOPUPNET",
            "01012345678", Map.of("phoneNumber", "01012345678"), Money.egp("50.00"));

    private StubBiller stub;

    @BeforeEach
    void start() throws IOException {
        stub = new StubBiller();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private TopUpNetAdapter adapter(String callbackUrl) {
        return new TopUpNetAdapter(TestProperties.topupnet(stub.baseUrl(), callbackUrl));
    }

    @Test
    void acceptedTopUpIsAcceptedWithTopUpNetsTransactionId() {
        stub.json("POST", "/api/topups", 202, "{\"requestId\":\"PL-4001\",\"transactionId\":\"TUN-000001\","
                + "\"status\":\"ACCEPTED\"}");

        BillerResult result = adapter("").pay(TOP_UP);

        assertThat(result).isEqualTo(BillerResult.accepted("TUN-000001"));
        assertThat(stub.last().body()).isEqualTo(
                "{\"requestId\":\"PL-4001\",\"msisdn\":\"01012345678\",\"amount\":50.00}");
    }

    @Test
    void configuredCallbackUrlIsSentWithTheTopUp() {
        stub.json("POST", "/api/topups", 202, "{\"transactionId\":\"TUN-1\",\"status\":\"ACCEPTED\"}");

        adapter("http://app:8080/api/v1/callbacks/topupnet").pay(TOP_UP);

        assertThat(stub.last().body()).contains("\"callbackUrl\":\"http://app:8080/api/v1/callbacks/topupnet\"");
    }

    @Test
    void rejectedTopUpIsRefusedWithTheFailureCode() {
        stub.json("POST", "/api/topups", 422, "{\"status\":\"REJECTED\",\"failureCode\":\"OPERATOR_BARRED\"}");

        BillerResult result = adapter("").pay(TOP_UP);

        assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
        assertThat(result.errorCode()).isEqualTo("OPERATOR_BARRED");
        assertThat(result.message()).contains("barred");
    }

    @Test
    void invalidNumberIsRefused() {
        stub.json("POST", "/api/topups", 400, "{\"code\":\"INVALID_MSISDN\",\"message\":\"bad\"}");

        BillerResult result = adapter("").pay(TOP_UP);

        assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
        assertThat(result.errorCode()).isEqualTo("INVALID_MSISDN");
    }

    @Test
    void downIsARefusalAndASlowAnswerIsNoAnswer() {
        stub.json("POST", "/api/topups", 503, "{\"code\":\"SERVICE_UNAVAILABLE\"}");
        assertThat(adapter("").pay(TOP_UP).errorCode()).isEqualTo("BILLER_UNAVAILABLE");

        stub.reply("POST", "/api/topups", new StubBiller.Reply(202, "application/json",
                "{\"status\":\"ACCEPTED\"}", 2000));
        assertThat(adapter("").pay(TOP_UP).outcome()).isEqualTo(BillerOutcome.TIMEOUT);
    }

    @Test
    void requeryMapsEveryTopUpNetStatus() {
        TopUpNetAdapter adapter = adapter("");

        stub.json("GET", "/api/topups/PL-4001", 200, "{\"transactionId\":\"TUN-1\",\"status\":\"ACCEPTED\"}");
        assertThat(adapter.queryStatus("PL-4001").outcome()).isEqualTo(BillerOutcome.ACCEPTED);

        stub.json("GET", "/api/topups/PL-4001", 200, "{\"transactionId\":\"TUN-1\",\"status\":\"SUCCESS\"}");
        assertThat(adapter.queryStatus("PL-4001")).isEqualTo(BillerResult.paid("TUN-1"));

        stub.json("GET", "/api/topups/PL-4001", 200,
                "{\"transactionId\":\"TUN-1\",\"status\":\"FAILED\",\"failureCode\":\"NUMBER_NOT_ELIGIBLE\"}");
        assertThat(adapter.queryStatus("PL-4001").errorCode()).isEqualTo("NUMBER_NOT_ELIGIBLE");

        stub.json("GET", "/api/topups/PL-4001", 404, "{\"code\":\"REQUEST_NOT_FOUND\"}");
        assertThat(adapter.queryStatus("PL-4001").errorCode()).isEqualTo("NOT_RECEIVED");
    }

    @Test
    void topUpsHaveNoBillToLookUp() {
        assertThatThrownBy(() -> adapter("").inquire(new BillInquiryRequest("TOPUPNET",
                Map.of("phoneNumber", "01012345678"))))
                .isInstanceOfSatisfying(BillInquiryException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("INQUIRY_NOT_SUPPORTED"));
    }
}
