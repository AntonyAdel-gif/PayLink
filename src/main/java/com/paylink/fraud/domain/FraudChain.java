package com.paylink.fraud.domain;

/**
 * The fraud rules linked as a Chain of Responsibility, in the order of brief section 2.6: blocked account,
 * single-payment limits, daily limit, velocity. The first rule that fails gives the reason (ambiguity 2).
 */
public final class FraudChain {

    private final FraudRule first;

    private FraudChain(FraudRule first) {
        this.first = first;
    }

    public static FraudChain standard() {
        FraudRule first = new BlockedAccountRule();
        first.linkWith(new AmountLimitRule())
                .linkWith(new DailyLimitRule())
                .linkWith(new VelocityRule());
        return new FraudChain(first);
    }

    public FraudResult evaluate(PaymentAttempt attempt, Limits limits) {
        return first.check(attempt, limits);
    }
}
