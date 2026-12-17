package com.paylink.mock.common;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

import org.springframework.stereotype.Component;

/**
 * Every payment a mock biller received, kept in memory (a restart clears it).
 *
 * <p>Payments are keyed by PayLink's payment reference, so the same reference sent twice is recorded once
 * and gets the first answer again. The ledger also produces the nightly settlement file (brief step 9).
 */
@Component
public class PaymentLedger {

    private final Map<String, ReceivedPayment> payments = new ConcurrentHashMap<>();
    private final List<ReceivedPayment> extraSettlementRecords = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong();
    private final Clock clock;

    public PaymentLedger(Clock clock) {
        this.clock = clock;
    }

    /**
     * Records a payment once. If the reference is new, {@code decide} builds the record; if it was already
     * received, the existing record is returned unchanged (idempotent on the payment reference).
     */
    public ReceivedPayment recordOnce(String paymentReference, Function<String, ReceivedPayment> decide) {
        return payments.computeIfAbsent(paymentReference, decide);
    }

    public Optional<ReceivedPayment> find(String paymentReference) {
        return Optional.ofNullable(payments.get(paymentReference));
    }

    /** Replaces the outcome of a payment (used when an asynchronous biller decides later). */
    public ReceivedPayment updateOutcome(String paymentReference, ReceivedPayment.Status status, String errorCode) {
        return payments.computeIfPresent(paymentReference, (ref, payment) -> payment.withOutcome(status, errorCode));
    }

    /** A new biller reference such as EC-000001. */
    public String nextBillerReference(String prefix) {
        return String.format("%s-%06d", prefix, sequence.incrementAndGet());
    }

    public Instant now() {
        return clock.instant();
    }

    /**
     * Adds a settlement record the biller claims it was paid, even if PayLink never got a confirmation.
     * Used to set up hard case 7 (the settlement file lists a payment PayLink has as Failed).
     */
    public ReceivedPayment addSettlementRecord(String paymentReference, String account, BigDecimal amount,
                                               Instant paidAt) {
        String billerReference = nextBillerReference("SET");
        ReceivedPayment record = new ReceivedPayment(paymentReference, billerReference, account, amount,
                ReceivedPayment.Status.PAID, paidAt == null ? clock.instant() : paidAt, null);
        extraSettlementRecords.add(record);
        return record;
    }

    /** PAID payments received on {@code date} (in {@code zone}), oldest first. */
    public List<ReceivedPayment> settlement(LocalDate date, ZoneId zone) {
        List<ReceivedPayment> result = new ArrayList<>();
        payments.values().stream()
                .filter(p -> p.status() == ReceivedPayment.Status.PAID)
                .forEach(result::add);
        result.addAll(extraSettlementRecords);
        return result.stream()
                .filter(p -> LocalDate.ofInstant(p.receivedAt(), zone).equals(date))
                .sorted(Comparator.comparing(ReceivedPayment::receivedAt))
                .toList();
    }

    public void clear() {
        payments.clear();
        extraSettlementRecords.clear();
        sequence.set(0);
    }
}
