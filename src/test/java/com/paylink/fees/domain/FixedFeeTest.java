package com.paylink.fees.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import org.junit.jupiter.api.Test;

/** US-16 AC1: electricity and water pay a fixed fee of 2.50 EGP. */
class FixedFeeTest {

    private final FeeStrategy fixed = new FixedFee(Money.egp("2.50"));

    @Test
    void chargesTheSameFeeForAnyAmount() {
        assertThat(fixed.feeFor(Money.egp("350.00"))).isEqualTo(Money.egp("2.50"));
        assertThat(fixed.feeFor(Money.egp("5.00"))).isEqualTo(Money.egp("2.50"));
        assertThat(fixed.feeFor(Money.egp("10000.00"))).isEqualTo(Money.egp("2.50"));
    }

    @Test
    void rejectsANegativeFee() {
        assertThatThrownBy(() -> new FixedFee(Money.egp("-1.00")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("negative");
    }
}
