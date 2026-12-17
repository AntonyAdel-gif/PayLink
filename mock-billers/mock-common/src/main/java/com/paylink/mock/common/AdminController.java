package com.paylink.mock.common;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-control endpoints every mock biller has. Not part of the biller's API: tests and the demo use them
 * to make the biller slow, refuse, go down, and to read the settlement file.
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    private static final String CSV_HEADER = "payment_reference,biller_reference,account,amount,paid_at";

    private final BehaviourStore behaviour;
    private final PaymentLedger ledger;
    private final List<ResettableState> resettables;
    private final ZoneId zone;
    private final String billerCode;

    public AdminController(BehaviourStore behaviour, PaymentLedger ledger, List<ResettableState> resettables,
                           ZoneId billerZone, @Value("${mock.biller-code}") String billerCode) {
        this.behaviour = behaviour;
        this.ledger = ledger;
        this.resettables = resettables;
        this.zone = billerZone;
        this.billerCode = billerCode;
    }

    @GetMapping("/behaviour")
    public MockBehaviour getBehaviour() {
        return behaviour.get();
    }

    /** Example body: {"mode":"SLOW","delayMs":12000}. */
    @PutMapping("/behaviour")
    public MockBehaviour setBehaviour(@RequestBody MockBehaviour newBehaviour) {
        behaviour.set(newBehaviour);
        return newBehaviour;
    }

    /** Back to NORMAL, and forget every received payment. */
    @PostMapping("/reset")
    public ResponseEntity<Void> reset() {
        behaviour.reset();
        ledger.clear();
        resettables.forEach(ResettableState::reset);
        return ResponseEntity.noContent().build();
    }

    /** Every payment this biller received, for debugging and tests. */
    @GetMapping("/payments/{paymentReference}")
    public ResponseEntity<ReceivedPayment> payment(@PathVariable String paymentReference) {
        return ResponseEntity.of(ledger.find(paymentReference));
    }

    /**
     * The settlement file for one day (brief step 9): every payment the biller was paid that day, as CSV.
     * Saved as {@code <biller>-<date>.csv}, e.g. electroco-2026-12-15.csv.
     */
    @GetMapping("/settlements/{date}")
    public ResponseEntity<String> settlement(@PathVariable LocalDate date) {
        String rows = ledger.settlement(date, zone).stream()
                .map(p -> String.join(",", p.paymentReference(), nullToEmpty(p.billerReference()),
                        nullToEmpty(p.account()), p.amount().toPlainString(), p.receivedAt().toString()))
                .collect(Collectors.joining("\n"));
        String body = rows.isEmpty() ? CSV_HEADER + "\n" : CSV_HEADER + "\n" + rows + "\n";
        String fileName = billerCode.toLowerCase(Locale.ROOT) + "-" + date + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header("Content-Disposition", "attachment; filename=\"" + fileName + "\"")
                .body(body);
    }

    /**
     * Adds a line to the settlement file without a real payment (hard case 7: the file lists a payment
     * PayLink has as Failed). Example body: {"paymentReference":"PL-1","account":"1234567890","amount":350.00}.
     */
    @PostMapping("/settlement-records")
    public ReceivedPayment addSettlementRecord(@RequestBody SettlementRecordRequest request) {
        return ledger.addSettlementRecord(request.paymentReference(), request.account(), request.amount(),
                request.paidAt());
    }

    /** Body of POST /admin/settlement-records. {@code paidAt} is optional (default: now). */
    public record SettlementRecordRequest(String paymentReference, String account, BigDecimal amount,
                                          Instant paidAt) {
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
