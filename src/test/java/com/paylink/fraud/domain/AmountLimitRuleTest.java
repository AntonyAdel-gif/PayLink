package com.paylink.fraud.domain;

import static com.paylink.fraud.domain.FraudTestData.SECTION_TWO_SIX;
import static com.paylink.fraud.domain.FraudTestData.attempt;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** US-18 AC1: a single payment must be between 5.00 and 10,000.00 EGP. */
class AmountLimitRuleTest {

    private final AmountLimitRule rule = new AmountLimitRule();

    @Test
    void rejectsAPaymentAboveTheMaximum() {
        FraudResult result = rule.check(attempt("10500.00"), SECTION_TWO_SIX);

        assertThat(result.passed()).isFalse();
        assertThat(result.ruleCode()).isEqualTo("ABOVE_MAXIMUM_PAYMENT");
        assertThat(result.reason()).isEqualTo("above the maximum single payment of 10,000.00 EGP");
    }

    @Test
    void rejectsAPaymentBelowTheMinimum() {
        FraudResult result = rule.check(attempt("4.00"), SECTION_TWO_SIX);

        assertThat(result.passed()).isFalse();
        assertThat(result.ruleCode()).isEqualTo("BELOW_MINIMUM_PAYMENT");
        assertThat(result.reason()).isEqualTo("below the minimum single payment of 5.00 EGP");
    }

    @Test
    void acceptsTheMinimumAndTheMaximumThemselves() {
        assertThat(rule.check(attempt("5.00"), SECTION_TWO_SIX).passed()).isTrue();
        assertThat(rule.check(attempt("10000.00"), SECTION_TWO_SIX).passed()).isTrue();
    }
}
