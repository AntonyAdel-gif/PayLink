package com.paylink.mock.electroco.v2;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.paylink.mock.common.ReceivedPayment;
import com.paylink.mock.electroco.ElectroCoBill;
import com.paylink.mock.electroco.ElectroCoBiller;
import com.paylink.mock.electroco.ElectroCoError;
import com.paylink.mock.electroco.ElectroCoException;

/**
 * ElectroCo API v2 (the change request of brief section 2.4): renamed fields in snake_case,
 * amounts in piasters (1 EGP = 100 piasters, whole numbers), and every request signed
 * (checked by {@link ElectroCoSignatureFilter}). Same business rules as v1.
 */
@RestController
@RequestMapping("/api/v2")
public class ElectroCoV2Controller {

    private static final BigDecimal PIASTERS_PER_POUND = BigDecimal.valueOf(100);

    private final ElectroCoBiller biller;

    public ElectroCoV2Controller(ElectroCoBiller biller) {
        this.biller = biller;
    }

    /** Bill inquiry: GET /api/v2/bills?meter_id=1234567890. */
    @GetMapping("/bills")
    public BillResponse bill(@RequestParam("meter_id") String meterId) {
        ElectroCoBill bill = biller.inquire(meterId);
        return new BillResponse(bill.meterNumber(), bill.customerName(), toPiasters(bill.amountDue()),
                bill.billNumber(), bill.dueDate());
    }

    /** Pays a bill. 200 SETTLED, or 422 DECLINED. Idempotent on {@code payment_ref}. */
    @PostMapping("/payments")
    public ResponseEntity<PaymentResponse> pay(@RequestBody PaymentRequest request) {
        if (request.amountPiasters() == null) {
            throw new ElectroCoException(ElectroCoError.INVALID_AMOUNT, "amount_piasters is required");
        }
        BigDecimal pounds = BigDecimal.valueOf(request.amountPiasters(), 2);
        return toResponse(biller.pay(request.paymentRef(), request.meterId(), pounds));
    }

    /** Status of a payment: GET /api/v2/payments/{payment_ref}. */
    @GetMapping("/payments/{paymentRef}")
    public ResponseEntity<PaymentResponse> status(@PathVariable String paymentRef) {
        return toResponse(biller.status(paymentRef));
    }

    private ResponseEntity<PaymentResponse> toResponse(ReceivedPayment payment) {
        boolean paid = payment.status() == ReceivedPayment.Status.PAID;
        PaymentResponse body = new PaymentResponse(payment.paymentReference(), paid ? "SETTLED" : "DECLINED",
                payment.billerReference(), toPiasters(payment.amount()), payment.receivedAt(),
                paid ? null : payment.errorCode());
        return paid ? ResponseEntity.ok(body) : ResponseEntity.unprocessableContent().body(body);
    }

    private static long toPiasters(BigDecimal pounds) {
        return pounds.multiply(PIASTERS_PER_POUND).longValueExact();
    }

    /** v2 inquiry answer, e.g. {"meter_id":"1234567890","due_amount_piasters":35000,...}. */
    public record BillResponse(
            @JsonProperty("meter_id") String meterId,
            @JsonProperty("holder_name") String holderName,
            @JsonProperty("due_amount_piasters") long dueAmountPiasters,
            @JsonProperty("invoice_no") String invoiceNo,
            @JsonProperty("due_date") LocalDate dueDate) {
    }

    /** v2 payment body, e.g. {"payment_ref":"PL-1","meter_id":"1234567890","amount_piasters":35000}. */
    public record PaymentRequest(
            @JsonProperty("payment_ref") String paymentRef,
            @JsonProperty("meter_id") String meterId,
            @JsonProperty("amount_piasters") Long amountPiasters) {
    }

    /** v2 payment answer. {@code state} is SETTLED or DECLINED; {@code decline_code} only when declined. */
    public record PaymentResponse(
            @JsonProperty("payment_ref") String paymentRef,
            @JsonProperty("state") String state,
            @JsonProperty("receipt_no") String receiptNo,
            @JsonProperty("amount_piasters") long amountPiasters,
            @JsonProperty("processed_at") Instant processedAt,
            @JsonProperty("decline_code") String declineCode) {
    }
}
