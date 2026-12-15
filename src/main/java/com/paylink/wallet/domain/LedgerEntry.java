package com.paylink.wallet.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/**
 * One immutable line of a wallet's ledger (FR-5). Entries are only added, never changed or deleted.
 * {@code amount} is signed: positive for a credit, negative for a debit, and never zero.
 *
 * <p>{@code holdId} and {@code paymentReference} are set for entries that belong to a payment.
 * {@code createdBy} is null only for automatic entries.
 */
public record LedgerEntry(
        UUID id,
        UUID walletId,
        LedgerEntryType type,
        Money amount,
        UUID holdId,
        String paymentReference,
        String source,
        String reason,
        UUID createdBy,
        Instant createdAt) {

    public LedgerEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(walletId, "walletId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(createdAt, "createdAt");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A ledger entry needs a reason");
        }
        if (amount.isZero()) {
            throw new DomainException("LEDGER_ZERO_AMOUNT", "A ledger entry cannot be 0.00");
        }
        if (type.isCredit() == amount.isNegative()) {
            throw new DomainException("LEDGER_WRONG_SIGN",
                    type + " must be a " + (type.isCredit() ? "credit (positive)" : "debit (negative)"));
        }
    }

    /**
     * Creates an entry of {@code type} for a positive {@code amount}; the sign is applied from the type.
     */
    public static LedgerEntry of(UUID walletId, LedgerEntryType type, Money amount, UUID holdId,
            String paymentReference, String source, String reason, UUID createdBy, Instant createdAt) {
        if (!amount.isGreaterThan(Money.ZERO)) {
            throw new DomainException("LEDGER_AMOUNT_NOT_POSITIVE", "Amount must be greater than 0.00");
        }
        Money signed = type.isCredit() ? amount : amount.negate();
        return new LedgerEntry(UUID.randomUUID(), walletId, type, signed, holdId, paymentReference, source, reason,
                createdBy, createdAt);
    }
}
