package com.paylink.fees.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** FR-17 / US-17: the agent earns 40 % of the service fee. */
class CommissionPolicyTest {

    private final CommissionPolicy policy = new CommissionPolicy(new BigDecimal("40"));

    @Test
    void paysFortyPercentOfTheFee() {
        assertThat(policy.commissionFor(Money.egp("2.50"))).isEqualTo(Money.egp("1.00"));
    }

    @Test
    void paysNothingWhenTheFeeIsZero() {
        // Decision 6: during a promotion the fee is 0, so the commission is 0.
        assertThat(policy.commissionFor(Money.ZERO)).isEqualTo(Money.ZERO);
    }

    @Test
    void roundsHalfUp() {
        // 40 % of 1.51 = 0.604 -> 0.60
        assertThat(policy.commissionFor(Money.egp("1.51"))).isEqualTo(Money.egp("0.60"));
    }

    @Test
    void rejectsANegativeFee() {
        assertThatThrownBy(() -> policy.commissionFor(Money.egp("-2.50")))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsAPercentageOutsideZeroToHundred() {
        assertThatThrownBy(() -> new CommissionPolicy(new BigDecimal("150")))
                .isInstanceOf(DomainException.class);
    }
}
