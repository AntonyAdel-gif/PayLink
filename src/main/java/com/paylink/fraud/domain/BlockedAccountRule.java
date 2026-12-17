package com.paylink.fraud.domain;

import java.util.Optional;

/** A blocked account cannot pay until the block ends or support unblocks it (FR-19, FR-21). */
public class BlockedAccountRule extends FraudRule {

    @Override
    protected Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits) {
        if (attempt.blocked()) {
            return Optional.of(FraudResult.reject("ACCOUNT_BLOCKED", "account is blocked"));
        }
        return Optional.empty();
    }
}
