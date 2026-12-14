package com.paylink.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void alwaysHasTwoDecimalPlaces() {
        assertThat(Money.egp("350").amount()).isEqualByComparingTo("350.00");
        assertThat(Money.egp("350").amount().scale()).isEqualTo(2);
        assertThat(Money.egp("350")).isEqualTo(Money.egp("350.00"));
    }

    @Test
    void rejectsMoreThanTwoDecimalPlacesInsteadOfRounding() {
        assertThatThrownBy(() -> Money.egp("1.005"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addsAndSubtractsExactly() {
        Money total = Money.egp("350.00").add(Money.egp("2.50"));

        assertThat(total).isEqualTo(Money.egp("352.50"));
        assertThat(Money.egp("500.00").subtract(total)).isEqualTo(Money.egp("147.50"));
    }

    @Test
    void percentageRoundsHalfUp() {
        assertThat(Money.egp("100.00").percentage(new BigDecimal("1.5"))).isEqualTo(Money.egp("1.50"));
        assertThat(Money.egp("33.33").percentage(new BigDecimal("1.5"))).isEqualTo(Money.egp("0.50"));
        assertThat(Money.egp("2.50").percentage(new BigDecimal("40"))).isEqualTo(Money.egp("1.00"));
    }

    @Test
    void comparesAndDetectsSign() {
        assertThat(Money.egp("10.00").isGreaterThan(Money.egp("9.99"))).isTrue();
        assertThat(Money.egp("9.99").isLessThan(Money.egp("10.00"))).isTrue();
        assertThat(Money.egp("1.00").max(Money.egp("0.50"))).isEqualTo(Money.egp("1.00"));
        assertThat(Money.egp("352.50").negate().isNegative()).isTrue();
        assertThat(Money.ZERO.isZero()).isTrue();
    }

    @Test
    void refusesToMixCurrencies() {
        Money usd = new Money(new BigDecimal("1.00"), "USD");

        assertThatThrownBy(() -> Money.egp("1.00").add(usd))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
