package com.paylink.mock.electroco.v1;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.mock.common.ReceivedPayment;
import com.paylink.mock.electroco.ElectroCoBill;
import com.paylink.mock.electroco.ElectroCoBiller;

/**
 * ElectroCo API v1: REST/JSON, amounts in pounds, no signing. See mock-billers/README.md for examples.
 */
@RestController
@RequestMapping("/api/v1")
public class ElectroCoV1Controller {

    private final ElectroCoBiller biller;

    public ElectroCoV1Controller(ElectroCoBiller biller) {
        this.biller = biller;
    }

    /** Bill inquiry by meter number. */
    @GetMapping("/bills/{meterNumber}")
    public BillResponse bill(@PathVariable String meterNumber) {
        ElectroCoBill bill = biller.inquire(meterNumber);
        return new BillResponse(bill.meterNumber(), bill.customerName(), bill.amountDue(), bill.billNumber(),
                bill.dueDate());
    }

    /** Pays a bill. 200 PAID, or 422 REFUSED. Idempotent on {@code reference}. */
    @PostMapping("/payments")
    public ResponseEntity<PaymentResponse> pay(@RequestBody PaymentRequest request) {
        ReceivedPayment payment = biller.pay(request.reference(), request.meterNumber(), request.amount());
        return toResponse(payment);
    }

    /** Status of a payment ElectroCo received (used to re-query payments in Unknown). */
    @GetMapping("/payments/{reference}")
    public ResponseEntity<PaymentResponse> status(@PathVariable String reference) {
        return toResponse(biller.status(reference));
    }

    private ResponseEntity<PaymentResponse> toResponse(ReceivedPayment payment) {
        boolean paid = payment.status() == ReceivedPayment.Status.PAID;
        PaymentResponse body = new PaymentResponse(payment.paymentReference(), paid ? "PAID" : "REFUSED",
                payment.billerReference(), payment.amount(), payment.receivedAt(),
                paid ? null : payment.errorCode(), paid ? null : biller.refusalMessage());
        return paid ? ResponseEntity.ok(body) : ResponseEntity.unprocessableContent().body(body);
    }

    /** GET /api/v1/bills/{meterNumber} response. */
    public record BillResponse(String meterNumber, String customerName, BigDecimal amountDue, String billNumber,
                               LocalDate dueDate) {
    }

    /** POST /api/v1/payments body. {@code amount} is the bill amount in pounds, e.g. 350.00. */
    public record PaymentRequest(String reference, String meterNumber, BigDecimal amount) {
    }

    /** Payment answer. {@code status} is PAID or REFUSED; errorCode and message are set only when refused. */
    public record PaymentResponse(String reference, String status, String receiptNumber, BigDecimal amount,
                                  Instant processedAt, String errorCode, String message) {
    }
}
