package com.paylink.fraud.domain;

import static com.paylink.fraud.domain.FraudTestData.SECTION_TWO_SIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/** The limits an admin can change (FR-24) must still make sense. */
class LimitsTest {

    @Test
    void givesEachVerificationLevelItsDailyLimit() {
        assertThat(SECTION_TWO_SIX.dailyLimitFor(false)).isEqualTo(Money.egp("5000.00"));
        assertThat(SECTION_TWO_SIX.dailyLimitFor(true)).isEqualTo(Money.egp("30000.00"));
    }

    @Test
    void rejectsAMinimumAboveTheMaximum() {
        assertThatThrownBy(() -> new Limits(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("200.00"),
                Money.egp("100.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_LIMITS");
    }

    @Test
    void rejectsAMinimumThatIsNotPositive() {
        assertThatThrownBy(() -> new Limits(Money.egp("5000.00"), Money.egp("30000.00"), Money.ZERO,
                Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsADailyLimitThatIsNotPositive() {
        assertThatThrownBy(() -> new Limits(Money.ZERO, Money.egp("30000.00"), Money.egp("5.00"),
                Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsAVelocityRuleThatAllowsNoPayment() {
        assertThatThrownBy(() -> new Limits(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("5.00"),
                Money.egp("10000.00"), 0, Duration.ofSeconds(60), Duration.ofMinutes(10)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsAnEmptyWindowOrBlock() {
        assertThatThrownBy(() -> new Limits(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("5.00"),
                Money.egp("10000.00"), 5, Duration.ZERO, Duration.ofMinutes(10)))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new Limits(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("5.00"),
                Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ZERO))
                .isInstanceOf(DomainException.class);
    }
}
