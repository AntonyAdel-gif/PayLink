package com.paylink.fees.domain;

import com.paylink.common.domain.Money;

/** The same fee for every amount, e.g. 2.50 EGP for electricity and water. */
public record FixedFee(Money fee) implements FeeStrategy {

    public FixedFee {
        FeeRules.requireNotNegative(fee, "fee");
    }

    @Override
    public Money feeFor(Money amount) {
        return fee;
    }
}
