package com.paylink.fees.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** US-16 AC2: mobile top-up pays 1.5 % with a minimum of 1.00 EGP. */
class PercentageFeeTest {

    private final FeeStrategy mobile = new PercentageFee(new BigDecimal("1.5"), Money.egp("1.00"));

    @Test
    void chargesThePercentageOfTheAmount() {
        assertThat(mobile.feeFor(Money.egp("100.00"))).isEqualTo(Money.egp("1.50"));
    }

    @Test
    void chargesTheMinimumWhenThePercentageIsSmaller() {
        assertThat(mobile.feeFor(Money.egp("50.00"))).isEqualTo(Money.egp("1.00"));
    }

    @Test
    void chargesTheMinimumWhenThePercentageEqualsIt() {
        assertThat(mobile.feeFor(Money.egp("66.67"))).isEqualTo(Money.egp("1.00"));
    }

    @Test
    void roundsHalfUpToTwoDecimals() {
        // 1.5 % of 333.33 = 4.99995 -> 5.00
        assertThat(mobile.feeFor(Money.egp("333.33"))).isEqualTo(Money.egp("5.00"));
    }

    @Test
    void rejectsAPercentageOutsideZeroToHundred() {
        assertThatThrownBy(() -> new PercentageFee(new BigDecimal("101"), Money.egp("1.00")))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new PercentageFee(new BigDecimal("-0.5"), Money.egp("1.00")))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsANegativeMinimum() {
        assertThatThrownBy(() -> new PercentageFee(new BigDecimal("1.5"), Money.egp("-1.00")))
                .isInstanceOf(DomainException.class);
    }
}
