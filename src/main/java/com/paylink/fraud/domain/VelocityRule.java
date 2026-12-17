package com.paylink.fraud.domain;

import java.util.Optional;

/**
 * More than the allowed number of payments in the velocity window rejects the payment and blocks the account
 * for the block duration (FR-19, US-21): by default the 6th payment in 60 seconds blocks it for 10 minutes.
 */
public class VelocityRule extends FraudRule {

    @Override
    protected Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits) {
        if (attempt.paymentsInWindow() < limits.velocityMaxPayments()) {
            return Optional.empty();
        }
        String reason = "more than " + limits.velocityMaxPayments() + " payments in "
                + FraudText.seconds(limits.velocityWindow()) + "; account blocked for "
                + FraudText.duration(limits.velocityBlockDuration());
        return Optional.of(FraudResult.rejectAndBlock("VELOCITY_EXCEEDED", reason,
                attempt.now().plus(limits.velocityBlockDuration())));
    }
}
