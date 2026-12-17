package com.paylink.fraud.domain;

import java.util.Optional;

/** A single payment must be between the minimum and the maximum, both included (FR-18, US-18 AC1). */
public class AmountLimitRule extends FraudRule {

    @Override
    protected Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits) {
        if (attempt.amount().isLessThan(limits.minSinglePayment())) {
            return Optional.of(FraudResult.reject("BELOW_MINIMUM_PAYMENT",
                    "below the minimum single payment of " + FraudText.money(limits.minSinglePayment())));
        }
        if (attempt.amount().isGreaterThan(limits.maxSinglePayment())) {
            return Optional.of(FraudResult.reject("ABOVE_MAXIMUM_PAYMENT",
                    "above the maximum single payment of " + FraudText.money(limits.maxSinglePayment())));
        }
        return Optional.empty();
    }
}
