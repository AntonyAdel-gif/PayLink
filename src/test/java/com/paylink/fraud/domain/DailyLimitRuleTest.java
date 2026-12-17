package com.paylink.fraud.domain;

import static com.paylink.fraud.domain.FraudTestData.SECTION_TWO_SIX;
import static com.paylink.fraud.domain.FraudTestData.attempt;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** US-18 AC2: Basic customers may pay 5,000.00 EGP a day, Verified customers 30,000.00 EGP. */
class DailyLimitRuleTest {

    private final DailyLimitRule rule = new DailyLimitRule();

    @Test
    void rejectsABasicCustomerGoingOverTheDailyLimit() {
        // 4,800.00 already paid today + 300.00 = 5,100.00
        FraudResult result = rule.check(attempt("300.00", false, "4800.00"), SECTION_TWO_SIX);

        assertThat(result.passed()).isFalse();
        assertThat(result.ruleCode()).isEqualTo("DAILY_LIMIT_EXCEEDED");
        assertThat(result.reason()).isEqualTo("daily limit of 5,000.00 EGP exceeded");
    }

    @Test
    void acceptsAPaymentThatReachesTheLimitExactly() {
        assertThat(rule.check(attempt("200.00", false, "4800.00"), SECTION_TWO_SIX).passed()).isTrue();
    }

    @Test
    void aVerifiedCustomerHasTheHigherLimit() {
        assertThat(rule.check(attempt("300.00", true, "4800.00"), SECTION_TWO_SIX).passed()).isTrue();

        FraudResult result = rule.check(attempt("1000.00", true, "29500.00"), SECTION_TWO_SIX);
        assertThat(result.passed()).isFalse();
        assertThat(result.reason()).isEqualTo("daily limit of 30,000.00 EGP exceeded");
    }
}
