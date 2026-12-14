package com.paylink.wallet.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/**
 * Money reserved for one payment (FR-12). It starts ACTIVE and ends exactly once: CAPTURED when the biller
 * confirms (the HOLD ledger entry becomes the final charge) or RELEASED when the payment fails (a HOLD_RELEASE
 * entry gives the money back).
 */
public class Hold {

    private final UUID id;
    private final UUID walletId;
    private final String paymentReference;
    private final Money amount;
    private HoldStatus status;
    private final Instant createdAt;
    private Instant closedAt;

    public Hold(UUID id, UUID walletId, String paymentReference, Money amount, HoldStatus status, Instant createdAt,
            Instant closedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.walletId = Objects.requireNonNull(walletId, "walletId");
        this.paymentReference = Objects.requireNonNull(paymentReference, "paymentReference");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.closedAt = closedAt;
    }

    /** A new ACTIVE hold. The amount must be greater than 0.00. */
    public static Hold place(UUID walletId, String paymentReference, Money amount, Instant now) {
        if (!amount.isGreaterThan(Money.ZERO)) {
            throw new DomainException("HOLD_AMOUNT_NOT_POSITIVE", "A hold must be greater than 0.00");
        }
        return new Hold(UUID.randomUUID(), walletId, paymentReference, amount, HoldStatus.ACTIVE, now, null);
    }

    /** The biller confirmed: the hold becomes the final charge. */
    public void capture(Instant now) {
        close(HoldStatus.CAPTURED, now);
    }

    /** The payment failed: the held money goes back to available. */
    public void release(Instant now) {
        close(HoldStatus.RELEASED, now);
    }

    /** Throws unless this hold belongs to {@code reference}, so a mixed-up call cannot touch another payment. */
    public void checkBelongsTo(String reference) {
        if (!paymentReference.equals(reference)) {
            throw new DomainException("HOLD_REFERENCE_MISMATCH",
                    "Hold " + id + " belongs to payment " + paymentReference + ", not " + reference);
        }
    }

    private void close(HoldStatus newStatus, Instant now) {
        if (status != HoldStatus.ACTIVE) {
            throw new DomainException("HOLD_NOT_ACTIVE", "Hold " + id + " is already " + status);
        }
        status = newStatus;
        closedAt = now;
    }

    public boolean isActive() {
        return status == HoldStatus.ACTIVE;
    }

    public UUID getId() {
        return id;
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

    public HoldStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
