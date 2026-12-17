package com.paylink.payment.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;

/**
 * A bill payment and its life cycle (brief section 2.5, FR-11).
 *
 * <p>Each public transition method checks that the move is allowed and records it in the history.
 * Today the check uses {@link PaymentStatus#canMoveTo}; the State pattern classes will replace it behind
 * these same methods, so the application services do not change.
 */
public final class Payment {

    public static final String ILLEGAL_TRANSITION = "PAYMENT_ILLEGAL_TRANSITION";

    private final UUID id;
    private final PaymentOrder order;
    private PaymentStatus status;
    private String statusReason;
    private UUID holdId;
    private String billerReference;
    private int requeryAttempts;
    private Instant unknownSince;
    private Instant nextRequeryAt;
    private final Instant createdAt;
    private Instant updatedAt;
    private final List<StatusChange> history;

    /** Rebuilds a saved payment. Use {@link #initiate} for a new one. */
    public Payment(UUID id, PaymentOrder order, PaymentStatus status, String statusReason, UUID holdId,
            String billerReference, int requeryAttempts, Instant unknownSince, Instant nextRequeryAt,
            Instant createdAt, Instant updatedAt, List<StatusChange> history) {
        this.id = Objects.requireNonNull(id, "id");
        this.order = Objects.requireNonNull(order, "order");
        this.status = Objects.requireNonNull(status, "status");
        this.statusReason = statusReason;
        this.holdId = holdId;
        this.billerReference = billerReference;
        this.requeryAttempts = requeryAttempts;
        this.unknownSince = unknownSince;
        this.nextRequeryAt = nextRequeryAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.history = new ArrayList<>(history);
    }

    /** A new payment in Initiated. */
    public static Payment initiate(UUID id, PaymentOrder order, Instant now) {
        Payment payment = new Payment(id, order, PaymentStatus.INITIATED, null, null, null, 0, null, null, now, now,
                List.of());
        payment.history.add(new StatusChange(null, PaymentStatus.INITIATED, "payment created", now));
        return payment;
    }

    /** Initiated -> Rejected: a fraud rule or a limit failed, or the wallet has too little money. */
    public void reject(String reason, Instant now) {
        moveTo(PaymentStatus.REJECTED, requireReason(reason), now);
    }

    /** Initiated -> FundsHeld: the wallet hold was placed. */
    public void holdFunds(UUID placedHoldId, Instant now) {
        Objects.requireNonNull(placedHoldId, "placedHoldId");
        moveTo(PaymentStatus.FUNDS_HELD, "funds held", now);
        this.holdId = placedHoldId;
    }

    /** FundsHeld -> SentToBiller. */
    public void sendToBiller(Instant now) {
        moveTo(PaymentStatus.SENT_TO_BILLER, "sent to " + order.billerCode(), now);
    }

    /** SentToBiller or Unknown -> Completed: the biller confirmed. */
    public void confirm(String confirmedBillerReference, String reason, Instant now) {
        moveTo(PaymentStatus.COMPLETED, reason, now);
        if (confirmedBillerReference != null) {
            this.billerReference = confirmedBillerReference;
        }
        clearRequery();
    }

    /** SentToBiller or Unknown -> Failed: the biller refused. */
    public void refuse(String reason, Instant now) {
        moveTo(PaymentStatus.FAILED, requireReason(reason), now);
        clearRequery();
    }

    /**
     * SentToBiller -> Unknown: no answer in time. The money stays held and the payment is re-queried,
     * first at {@code firstRequeryAt}.
     */
    public void timeout(Instant now, Instant firstRequeryAt) {
        moveTo(PaymentStatus.UNKNOWN, "no answer from " + order.billerCode() + " in time", now);
        this.unknownSince = now;
        this.nextRequeryAt = firstRequeryAt;
    }

    /** Failed -> Refunded: the hold was released to the wallet. Unknown can never be refunded. */
    public void refund(Instant now) {
        moveTo(PaymentStatus.REFUNDED, "held money returned to the wallet", now);
    }

    /** The biller gave a sync "accepted" answer; the final answer comes by callback. */
    public void recordBillerReference(String acceptedBillerReference, Instant now) {
        if (acceptedBillerReference != null) {
            this.billerReference = acceptedBillerReference;
            this.updatedAt = now;
        }
    }

    /**
     * A re-query of an Unknown payment gave no final answer. {@code next} is the next re-query time, or null
     * after the last one: the payment then waits for reconciliation and is never refunded automatically.
     */
    public void recordRequeryWithoutAnswer(Instant next, Instant now) {
        if (status != PaymentStatus.UNKNOWN) {
            throw illegal("re-query", status);
        }
        requeryAttempts++;
        nextRequeryAt = next;
        updatedAt = now;
    }

    private void moveTo(PaymentStatus target, String reason, Instant now) {
        if (!status.canMoveTo(target)) {
            throw illegal(target.name(), status);
        }
        history.add(new StatusChange(status, target, reason, now));
        this.status = target;
        this.statusReason = reason;
        this.updatedAt = now;
    }

    private void clearRequery() {
        this.nextRequeryAt = null;
    }

    private DomainException illegal(String target, PaymentStatus current) {
        return new DomainException(ILLEGAL_TRANSITION,
                "Payment " + order.reference() + " cannot move from " + current + " to " + target);
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("a reason is required");
        }
        return reason;
    }

    public UUID getId() {
        return id;
    }

    public PaymentOrder getOrder() {
        return order;
    }

    public String getReference() {
        return order.reference();
    }

    public PaymentStatus getStatus() {
        return status;
    }

    /** The reason of the last state change, e.g. the rejection or failure reason. */
    public String getStatusReason() {
        return statusReason;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public String getBillerReference() {
        return billerReference;
    }

    public int getRequeryAttempts() {
        return requeryAttempts;
    }

    public Instant getUnknownSince() {
        return unknownSince;
    }

    public Instant getNextRequeryAt() {
        return nextRequeryAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** Every state change, oldest first. */
    public List<StatusChange> getHistory() {
        return List.copyOf(history);
    }
}
