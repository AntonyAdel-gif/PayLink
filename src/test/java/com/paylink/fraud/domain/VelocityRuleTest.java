package com.paylink.fraud.domain;

import static com.paylink.fraud.domain.FraudTestData.NOW;
import static com.paylink.fraud.domain.FraudTestData.SECTION_TWO_SIX;
import static com.paylink.fraud.domain.FraudTestData.attemptAfter;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** US-21 AC1: more than 5 payments in 60 seconds blocks the account for 10 minutes. */
class VelocityRuleTest {

    private final VelocityRule rule = new VelocityRule();

    @Test
    void theSixthPaymentInSixtySecondsIsRejectedAndBlocksTheAccount() {
        FraudResult result = rule.check(attemptAfter(5), SECTION_TWO_SIX);

        assertThat(result.passed()).isFalse();
        assertThat(result.ruleCode()).isEqualTo("VELOCITY_EXCEEDED");
        assertThat(result.reason()).contains("5 payments in 60 seconds", "blocked for 10 minutes");
        assertThat(result.blockUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
    }

    @Test
    void theFifthPaymentIsStillAllowed() {
        FraudResult result = rule.check(attemptAfter(4), SECTION_TWO_SIX);

        assertThat(result.passed()).isTrue();
        assertThat(result.blockUntil()).isNull();
    }
}
