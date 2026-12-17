package com.paylink.fraud.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * A payment the fraud rules judge, with the payer's history up to now: {@code paidToday} counts payments that
 * count toward the daily limit, {@code paymentsInWindow} the payments made in the velocity window.
 */
public record PaymentAttempt(
        UUID userId,
        boolean verified,
        boolean blocked,
        Money amount,
        Money paidToday,
        int paymentsInWindow,
        Instant now) {

    public PaymentAttempt {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(now, "now");
        paidToday = paidToday == null ? Money.ZERO : paidToday;
    }
}
