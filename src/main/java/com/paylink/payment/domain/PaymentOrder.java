package com.paylink.payment.domain;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/**
 * What was asked for: who pays, from which wallet, to which biller, and how much. It never changes after the
 * payment is created. {@code walletId} is the payer's wallet: the customer's, or the agent's for an agent
 * payment (US-17).
 */
public record PaymentOrder(
        String reference,
        String idempotencyKey,
        UUID payerUserId,
        UUID walletId,
        boolean agentPayment,
        UUID serviceId,
        String billerCode,
        String accountRef,
        Map<String, String> fields,
        Money amount,
        Money fee) {

    public PaymentOrder {
        requireText(reference, "reference");
        requireText(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(payerUserId, "payerUserId");
        Objects.requireNonNull(walletId, "walletId");
        Objects.requireNonNull(serviceId, "serviceId");
        requireText(billerCode, "billerCode");
        requireText(accountRef, "accountRef");
        fields = Map.copyOf(fields);
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(fee, "fee");
        if (amount.isNegative() || amount.isZero()) {
            throw new DomainException("INVALID_AMOUNT", "The amount must be greater than 0.00");
        }
        if (fee.isNegative()) {
            throw new DomainException("INVALID_FEE", "The fee cannot be negative");
        }
    }

    /** Bill amount plus fee: the money held and finally charged. */
    public Money total() {
        return amount.add(fee);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
