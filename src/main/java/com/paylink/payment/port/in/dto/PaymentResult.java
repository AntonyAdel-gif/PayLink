package com.paylink.payment.port.in.dto;

import com.paylink.common.domain.Money;

/**
 * Answer to a payment request. {@code status} is the payment state name (e.g. COMPLETED, UNKNOWN).
 * {@code replayed} is true when the idempotency key was already used and the original result is returned
 * (FR-10, hard case 1).
 */
public record PaymentResult(
        String reference,
        String status,
        Money amount,
        Money fee,
        Money total,
        String message,
        boolean replayed) {
}
