package com.paylink.fraud.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** The limits of brief section 2.6 and payment attempts to check against them. */
final class FraudTestData {

    static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    static final UUID USER = UUID.fromString("33333333-0000-0000-0000-000000000001");

    static final Limits SECTION_TWO_SIX = new Limits(Money.egp("5000.00"), Money.egp("30000.00"),
            Money.egp("5.00"), Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10));

    private FraudTestData() {
    }

    /** A Basic, unblocked customer who paid nothing today and made no payment in the last 60 seconds. */
    static PaymentAttempt attempt(String amount) {
        return new PaymentAttempt(USER, false, false, Money.egp(amount), Money.ZERO, 0, NOW);
    }

    static PaymentAttempt attempt(String amount, boolean verified, String paidToday) {
        return new PaymentAttempt(USER, verified, false, Money.egp(amount), Money.egp(paidToday), 0, NOW);
    }

    static PaymentAttempt attemptAfter(int paymentsInWindow) {
        return new PaymentAttempt(USER, false, false, Money.egp("100.00"), Money.ZERO, paymentsInWindow, NOW);
    }

    static PaymentAttempt blockedAttempt(String amount) {
        return new PaymentAttempt(USER, false, true, Money.egp(amount), Money.ZERO, 0, NOW);
    }
}
