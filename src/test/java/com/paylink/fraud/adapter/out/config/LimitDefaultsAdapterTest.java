package com.paylink.fraud.adapter.out.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.fraud.adapter.out.config.LimitDefaultsProperties.Daily;
import com.paylink.fraud.adapter.out.config.LimitDefaultsProperties.LimitValues;
import com.paylink.fraud.adapter.out.config.LimitDefaultsProperties.SinglePayment;
import com.paylink.fraud.adapter.out.config.LimitDefaultsProperties.Velocity;
import com.paylink.fraud.domain.Limits;

/** The paylink.limits and paylink.velocity blocks of application.yml become the default limits. */
class LimitDefaultsAdapterTest {

    private static final LimitValues SECTION_TWO_SIX_LIMITS = new LimitValues(
            new Daily(new BigDecimal("5000.00"), new BigDecimal("30000.00")),
            new SinglePayment(new BigDecimal("5.00"), new BigDecimal("10000.00")));
    private static final Velocity SECTION_TWO_SIX_VELOCITY =
            new Velocity(5, Duration.ofSeconds(60), Duration.ofMinutes(10));

    @Test
    void readsTheLimitsOfSectionTwoSix() {
        Limits limits = new LimitDefaultsAdapter(
                new LimitDefaultsProperties(SECTION_TWO_SIX_LIMITS, SECTION_TWO_SIX_VELOCITY)).defaults();

        assertThat(limits).isEqualTo(new Limits(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("5.00"),
                Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10)));
    }

    @Test
    void failsAtStartupWhenTheVelocityRuleIsMissing() {
        assertThatThrownBy(() -> new LimitDefaultsAdapter(new LimitDefaultsProperties(SECTION_TWO_SIX_LIMITS, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("paylink.velocity");
    }

    @Test
    void failsAtStartupWhenALimitIsMissing() {
        LimitValues noDaily = new LimitValues(null, SECTION_TWO_SIX_LIMITS.singlePayment());

        assertThatThrownBy(() -> new LimitDefaultsAdapter(new LimitDefaultsProperties(noDaily,
                SECTION_TWO_SIX_VELOCITY)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("paylink.limits");
    }

    @Test
    void failsAtStartupWhenTheLimitsMakeNoSense() {
        LimitValues minAboveMax = new LimitValues(SECTION_TWO_SIX_LIMITS.daily(),
                new SinglePayment(new BigDecimal("200.00"), new BigDecimal("100.00")));

        assertThatThrownBy(() -> new LimitDefaultsAdapter(new LimitDefaultsProperties(minAboveMax,
                SECTION_TWO_SIX_VELOCITY)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("paylink.limits");
    }
}
