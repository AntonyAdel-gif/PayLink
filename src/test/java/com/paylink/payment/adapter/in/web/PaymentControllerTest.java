package com.paylink.payment.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.InquireBillUseCase;
import com.paylink.payment.port.in.PayBillUseCase;
import com.paylink.payment.port.in.SearchPaymentUseCase;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.in.dto.QuoteView;

/** Web-layer test of the payment endpoints: status codes, headers and JSON, without a database. */
@WebMvcTest({PaymentController.class, BillInquiryController.class})
class PaymentControllerTest {

    private static final UUID PAYER = UUID.randomUUID();
    private static final UUID SERVICE = UUID.randomUUID();
    private static final String BODY = """
            {"serviceId": "%s", "fields": {"meterNumber": "12345678"}, "amount": 350.00}
            """.formatted(SERVICE);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PayBillUseCase payBill;

    @MockitoBean
    private SearchPaymentUseCase search;

    @MockitoBean
    private InquireBillUseCase inquire;

    private static PaymentResult result(boolean replayed) {
        return new PaymentResult("PL-1001", "COMPLETED", Money.egp("350.00"), Money.egp("2.50"),
                Money.egp("352.50"), "Payment completed", replayed);
    }

    @Test
    void newPaymentIs201() throws Exception {
        when(payBill.pay(any(), eq("K1"))).thenReturn(result(false));

        mockMvc.perform(post("/api/v1/payments").header("X-User-Id", PAYER).header("Idempotency-Key", "K1")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference").value("PL-1001"))
                .andExpect(jsonPath("$.total.amount").value(352.50))
                .andExpect(jsonPath("$.replayed").value(false));
        verify(payBill).pay(any(), eq("K1"));
    }

    @Test
    void repeatedKeyIs200WithTheFirstResult() throws Exception {
        when(payBill.pay(any(), eq("K1"))).thenReturn(result(true));

        mockMvc.perform(post("/api/v1/payments").header("X-User-Id", PAYER).header("Idempotency-Key", "K1")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(true));
    }

    @Test
    void missingAmountIs400() throws Exception {
        mockMvc.perform(post("/api/v1/payments").header("X-User-Id", PAYER).header("Idempotency-Key", "K1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\": \"%s\"}".formatted(SERVICE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void unknownReferenceIs404() throws Exception {
        when(search.findByReference("PL-404")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/payments/{reference}", "PL-404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_FOUND"));
    }

    @Test
    void inquiryReturnsTheQuote() throws Exception {
        when(inquire.inquire(any())).thenReturn(new QuoteView(SERVICE, "ELECTROCO", "12345678", "Sara Ahmed",
                Money.egp("350.00"), Money.egp("2.50"), Money.egp("352.50")));

        mockMvc.perform(post("/api/v1/services/{id}/inquiry", SERVICE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fields\": {\"meterNumber\": \"12345678\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.amount").value(352.50))
                .andExpect(jsonPath("$.customerName").value("Sara Ahmed"));
    }
}
