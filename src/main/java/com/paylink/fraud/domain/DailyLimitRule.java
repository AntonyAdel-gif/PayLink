package com.paylink.fraud.domain;

import java.util.Optional;

import com.paylink.common.domain.Money;

/**
 * Today's payments plus this one must stay within the daily limit of the payer's level (FR-18, US-18 AC2).
 * Reaching the limit exactly is allowed.
 */
public class DailyLimitRule extends FraudRule {

    @Override
    protected Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits) {
        Money limit = limits.dailyLimitFor(attempt.verified());
        if (attempt.paidToday().add(attempt.amount()).isGreaterThan(limit)) {
            return Optional.of(FraudResult.reject("DAILY_LIMIT_EXCEEDED",
                    "daily limit of " + FraudText.money(limit) + " exceeded"));
        }
        return Optional.empty();
    }
}
