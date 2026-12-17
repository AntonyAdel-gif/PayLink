package com.paylink.fraud.domain;

import static com.paylink.fraud.domain.FraudTestData.SECTION_TWO_SIX;
import static com.paylink.fraud.domain.FraudTestData.attempt;
import static com.paylink.fraud.domain.FraudTestData.blockedAttempt;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** FR-19, FR-21: a blocked account cannot pay. */
class BlockedAccountRuleTest {

    private final BlockedAccountRule rule = new BlockedAccountRule();

    @Test
    void rejectsABlockedAccount() {
        FraudResult result = rule.check(blockedAttempt("100.00"), SECTION_TWO_SIX);

        assertThat(result.passed()).isFalse();
        assertThat(result.ruleCode()).isEqualTo("ACCOUNT_BLOCKED");
        assertThat(result.blockUntil()).isNull();
    }

    @Test
    void passesAnAccountThatIsNotBlocked() {
        assertThat(rule.check(attempt("100.00"), SECTION_TWO_SIX).passed()).isTrue();
    }
}
