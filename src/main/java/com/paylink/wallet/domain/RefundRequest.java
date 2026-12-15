package com.paylink.wallet.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/**
 * FR-27: a customer's request to refund a completed payment. No money moves until support approves it; then a
 * compensating REFUND ledger entry is written and the payment itself stays Completed.
 */
public class RefundRequest {

    private final UUID id;
    private final UUID customerId;
    private final UUID walletId;
    private final String paymentReference;
    private final Money amount;
    private final String reason;
    private RefundRequestStatus status;
    private final Instant requestedAt;
    private Instant decidedAt;
    private UUID decidedBy;
    private String decisionReason;

    public RefundRequest(UUID id, UUID customerId, UUID walletId, String paymentReference, Money amount,
            String reason, RefundRequestStatus status, Instant requestedAt, Instant decidedAt, UUID decidedBy,
            String decisionReason) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.walletId = Objects.requireNonNull(walletId, "walletId");
        this.paymentReference = Objects.requireNonNull(paymentReference, "paymentReference");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.reason = reason;
        this.status = Objects.requireNonNull(status, "status");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.decidedAt = decidedAt;
        this.decidedBy = decidedBy;
        this.decisionReason = decisionReason;
    }

    /** A new PENDING request. The amount must be greater than 0.00. */
    public static RefundRequest open(UUID customerId, UUID walletId, String paymentReference, Money amount,
            String reason, Instant now) {
        if (!amount.isGreaterThan(Money.ZERO)) {
            throw new DomainException("REFUND_AMOUNT_NOT_POSITIVE", "A refund must be greater than 0.00");
        }
        return new RefundRequest(UUID.randomUUID(), customerId, walletId, paymentReference, amount, reason,
                RefundRequestStatus.PENDING, now, null, null, null);
    }

    public void approve(UUID supportId, Instant now) {
        decide(RefundRequestStatus.APPROVED, supportId, null, now);
    }

    /** Rejecting needs a reason, so the customer can be told why. */
    public void reject(UUID supportId, String why, Instant now) {
        if (why == null || why.isBlank()) {
            throw new DomainException("REFUND_REJECT_REASON_REQUIRED", "A rejected refund needs a reason");
        }
        decide(RefundRequestStatus.REJECTED, supportId, why, now);
    }

    private void decide(RefundRequestStatus newStatus, UUID supportId, String why, Instant now) {
        Objects.requireNonNull(supportId, "supportId");
        if (status != RefundRequestStatus.PENDING) {
            throw new DomainException("REFUND_ALREADY_DECIDED", "Refund request " + id + " is already " + status);
        }
        status = newStatus;
        decidedBy = supportId;
        decisionReason = why;
        decidedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public Money getAmount() {
        return amount;
    }

    public String getReason() {
        return reason;
    }

    public RefundRequestStatus getStatus() {
        return status;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public UUID getDecidedBy() {
        return decidedBy;
    }

    public String getDecisionReason() {
        return decisionReason;
    }
}
