package com.paylink.fees.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import org.junit.jupiter.api.Test;

/** US-16 AC2: internet pays 2.00 EGP up to 200.00 EGP and 4.00 EGP above. */
class TieredFeeTest {

    private final FeeStrategy internet = new TieredFee(Money.egp("200.00"), Money.egp("2.00"), Money.egp("4.00"));

    @Test
    void chargesTheLowFeeBelowTheThreshold() {
        assertThat(internet.feeFor(Money.egp("150.00"))).isEqualTo(Money.egp("2.00"));
    }

    @Test
    void chargesTheLowFeeAtExactlyTheThreshold() {
        assertThat(internet.feeFor(Money.egp("200.00"))).isEqualTo(Money.egp("2.00"));
    }

    @Test
    void chargesTheHighFeeAboveTheThreshold() {
        assertThat(internet.feeFor(Money.egp("200.01"))).isEqualTo(Money.egp("4.00"));
        assertThat(internet.feeFor(Money.egp("250.00"))).isEqualTo(Money.egp("4.00"));
    }

    @Test
    void rejectsANonPositiveThreshold() {
        assertThatThrownBy(() -> new TieredFee(Money.egp("0.00"), Money.egp("2.00"), Money.egp("4.00")))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsNegativeFees() {
        assertThatThrownBy(() -> new TieredFee(Money.egp("200.00"), Money.egp("-2.00"), Money.egp("4.00")))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new TieredFee(Money.egp("200.00"), Money.egp("2.00"), Money.egp("-4.00")))
                .isInstanceOf(DomainException.class);
    }
}
