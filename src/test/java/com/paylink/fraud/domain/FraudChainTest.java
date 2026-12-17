package com.paylink.fraud.domain;

import static com.paylink.fraud.domain.FraudTestData.NOW;
import static com.paylink.fraud.domain.FraudTestData.SECTION_TWO_SIX;
import static com.paylink.fraud.domain.FraudTestData.USER;
import static com.paylink.fraud.domain.FraudTestData.attempt;
import static com.paylink.fraud.domain.FraudTestData.blockedAttempt;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;

/**
 * The rules run as a Chain of Responsibility: blocked account, amount limits, daily limit, velocity. The first
 * rule that fails stops the chain, and its reason is the one shown (ambiguity 2: single-payment limits first).
 */
class FraudChainTest {

    private final FraudChain chain = FraudChain.standard();

    @Test
    void passesAPaymentThatBreaksNoRule() {
        FraudResult result = chain.evaluate(attempt("350.00"), SECTION_TWO_SIX);

        assertThat(result.passed()).isTrue();
        assertThat(result.ruleCode()).isNull();
    }

    @Test
    void aBlockedAccountIsCheckedFirst() {
        assertThat(chain.evaluate(blockedAttempt("10500.00"), SECTION_TWO_SIX).ruleCode())
                .isEqualTo("ACCOUNT_BLOCKED");
    }

    @Test
    void theSinglePaymentLimitIsCheckedBeforeTheDailyLimit() {
        // breaks both: above 10,000.00 and above the 5,000.00 daily limit
        assertThat(chain.evaluate(attempt("10500.00", false, "0.00"), SECTION_TWO_SIX).ruleCode())
                .isEqualTo("ABOVE_MAXIMUM_PAYMENT");
    }

    @Test
    void theDailyLimitIsCheckedBeforeVelocity() {
        PaymentAttempt both = new PaymentAttempt(USER, false, false, Money.egp("300.00"), Money.egp("4800.00"), 5,
                NOW);

        FraudResult result = chain.evaluate(both, SECTION_TWO_SIX);

        assertThat(result.ruleCode()).isEqualTo("DAILY_LIMIT_EXCEEDED");
        assertThat(result.blockUntil()).isNull();
    }

    @Test
    void velocityIsTheLastRule() {
        PaymentAttempt sixth = new PaymentAttempt(USER, false, false, Money.egp("100.00"), Money.ZERO, 5, NOW);

        assertThat(chain.evaluate(sixth, SECTION_TWO_SIX).ruleCode()).isEqualTo("VELOCITY_EXCEEDED");
    }
}
