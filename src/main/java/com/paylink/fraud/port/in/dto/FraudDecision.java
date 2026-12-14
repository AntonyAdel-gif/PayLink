package com.paylink.fraud.port.in.dto;

/** Result of the fraud chain. When {@code passed} is false, {@code ruleCode} names the rule that failed. */
public record FraudDecision(boolean passed, String ruleCode, String reason) {

    public static FraudDecision pass() {
        return new FraudDecision(true, null, null);
    }

    public static FraudDecision reject(String ruleCode, String reason) {
        return new FraudDecision(false, ruleCode, reason);
    }
}
