package com.paylink.payment.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.domain.state.PaymentState;

/**
 * A bill payment and its life cycle (brief section 2.5, FR-11).
 *
 * <p>Each public transition method asks the current {@link PaymentState} (State pattern) for the next state,
 * so a move that is not drawn is refused, and records the change in the history.
 */
public final class Payment {

    public static final String ILLEGAL_TRANSITION = PaymentState.ILLEGAL_TRANSITION;

    private final UUID id;
    private final PaymentOrder order;
    private PaymentState state;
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
        this.state = PaymentState.of(Objects.requireNonNull(status, "status"));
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
        moveTo(() -> state.reject(), requireReason(reason), now);
    }

    /** Initiated -> FundsHeld: the wallet hold was placed. */
    public void holdFunds(UUID placedHoldId, Instant now) {
        Objects.requireNonNull(placedHoldId, "placedHoldId");
        moveTo(() -> state.holdFunds(), "funds held", now);
        this.holdId = placedHoldId;
    }

    /** FundsHeld -> SentToBiller. */
    public void sendToBiller(Instant now) {
        moveTo(() -> state.sendToBiller(), "sent to " + order.billerCode(), now);
    }

    /** SentToBiller or Unknown -> Completed: the biller confirmed. */
    public void confirm(String confirmedBillerReference, String reason, Instant now) {
        moveTo(() -> state.confirm(), reason, now);
        if (confirmedBillerReference != null) {
            this.billerReference = confirmedBillerReference;
        }
        clearRequery();
    }

    /** SentToBiller or Unknown -> Failed: the biller refused. */
    public void refuse(String reason, Instant now) {
        moveTo(() -> state.refuse(), requireReason(reason), now);
        clearRequery();
    }

    /**
     * SentToBiller -> Unknown: no answer in time. The money stays held and the payment is re-queried,
     * first at {@code firstRequeryAt}.
     */
    public void timeout(Instant now, Instant firstRequeryAt) {
        moveTo(() -> state.timeout(), "no answer from " + order.billerCode() + " in time", now);
        this.unknownSince = now;
        this.nextRequeryAt = firstRequeryAt;
    }

    /** Failed -> Refunded: the hold was released to the wallet. Unknown can never be refunded. */
    public void refund(Instant now) {
        moveTo(() -> state.refund(), "held money returned to the wallet", now);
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
        state = ask(() -> state.requery());
        requeryAttempts++;
        nextRequeryAt = next;
        updatedAt = now;
    }

    /**
     * {@code next} is evaluated by the caller, so a refused move throws before anything here changes. The
     * state's message is prefixed with this payment's reference.
     */
    private void moveTo(Supplier<PaymentState> next, String reason, Instant now) {
        PaymentState target = ask(next);
        history.add(new StatusChange(state.status(), target.status(), reason, now));
        this.state = target;
        this.statusReason = reason;
        this.updatedAt = now;
    }

    private PaymentState ask(Supplier<PaymentState> next) {
        try {
            return next.get();
        } catch (DomainException refused) {
            throw new DomainException(refused.getCode(),
                    "Payment " + order.reference() + ": " + refused.getMessage());
        }
    }

    private void clearRequery() {
        this.nextRequeryAt = null;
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
        return state.status();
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
