package com.paylink.fraud.domain;

import java.time.Instant;

/**
 * The answer of the fraud rules. When {@code passed} is false, {@code ruleCode} and {@code reason} name the rule
 * that failed; {@code blockUntil} is set when the account must also be blocked (velocity, FR-19).
 */
public record FraudResult(boolean passed, String ruleCode, String reason, Instant blockUntil) {

    private static final FraudResult PASS = new FraudResult(true, null, null, null);

    public static FraudResult pass() {
        return PASS;
    }

    public static FraudResult reject(String ruleCode, String reason) {
        return new FraudResult(false, ruleCode, reason, null);
    }

    public static FraudResult rejectAndBlock(String ruleCode, String reason, Instant blockUntil) {
        return new FraudResult(false, ruleCode, reason, blockUntil);
    }
}
