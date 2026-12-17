package com.paylink.fraud.domain;

import java.util.Optional;

/**
 * One link of the fraud chain (Chain of Responsibility). A rule either rejects the payment, which stops the
 * chain, or hands it to the next rule. The last rule passes it.
 */
public abstract class FraudRule {

    private FraudRule next;

    /** Links {@code nextRule} after this one and returns it, so a chain reads a.linkWith(b).linkWith(c). */
    public FraudRule linkWith(FraudRule nextRule) {
        this.next = nextRule;
        return nextRule;
    }

    /** Runs this rule, then the rest of the chain if this rule does not reject. */
    public final FraudResult check(PaymentAttempt attempt, Limits limits) {
        Optional<FraudResult> rejection = evaluate(attempt, limits);
        if (rejection.isPresent()) {
            return rejection.get();
        }
        return next == null ? FraudResult.pass() : next.check(attempt, limits);
    }

    /** The rejection of this rule, or empty if the payment does not break it. */
    protected abstract Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits);
}
