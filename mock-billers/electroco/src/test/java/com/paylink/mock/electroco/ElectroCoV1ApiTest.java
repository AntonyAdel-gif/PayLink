package com.paylink.mock.electroco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ElectroCoV1ApiTest {

    private static final String PAY_BODY = """
            {"reference":"PL-1001","meterNumber":"1234567890","amount":350.00}""";

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void reset() throws Exception {
        mvc.perform(post("/admin/reset")).andExpect(status().isNoContent());
    }

    @Test
    void inquiryReturnsTheBillForAKnownMeter() throws Exception {
        mvc.perform(get("/api/v1/bills/1234567890"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meterNumber").value("1234567890"))
                .andExpect(jsonPath("$.amountDue").value(350.00))
                .andExpect(jsonPath("$.customerName").value("Sara Ahmed"));
    }

    @Test
    void inquiryForAnUnknownMeterIs404WithElectroCoErrorCode() throws Exception {
        mvc.perform(get("/api/v1/bills/0000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("METER_NOT_FOUND"));
    }

    @Test
    void paymentIsConfirmedImmediately() throws Exception {
        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(PAY_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.receiptNumber").value("EC-000001"));
    }

    @Test
    void sameReferenceTwiceIsPaidOnceAndGetsTheSameReceipt() throws Exception {
        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(PAY_BODY))
                .andExpect(jsonPath("$.receiptNumber").value("EC-000001"));
        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(PAY_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptNumber").value("EC-000001"));
    }

    @Test
    void refuseModeRefusesWithTheConfiguredCode() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"REFUSE\",\"errorCode\":\"ACCOUNT_SUSPENDED\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(PAY_BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value("REFUSED"))
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void downModeAnswers503() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"DOWN\"}"));

        mvc.perform(get("/api/v1/bills/1234567890"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void slowModeWaitsBeforeAnswering() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mode\":\"SLOW\",\"delayMs\":300}"));

        long start = System.nanoTime();
        mvc.perform(get("/api/v1/bills/1234567890")).andExpect(status().isOk());
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(elapsedMs).isGreaterThanOrEqualTo(300);
    }

    @Test
    void statusQueryReturnsAPaymentElectroCoReceived() throws Exception {
        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(PAY_BODY));

        mvc.perform(get("/api/v1/payments/PL-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        mvc.perform(get("/api/v1/payments/PL-NEVER-SENT"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PAYMENT_NOT_FOUND"));
    }

    @Test
    void settlementFileListsTodaysPaidPaymentsAsCsv() throws Exception {
        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(PAY_BODY));
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Cairo"));

        mvc.perform(get("/admin/settlements/" + today))
                .andExpect(status().isOk())
                .andExpect(content().string(startsWith(
                        "payment_reference,biller_reference,account,amount,paid_at\n"
                                + "PL-1001,EC-000001,1234567890,350.00,")));
    }
}
