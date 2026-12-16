package com.paylink.fees.domain;

import com.paylink.common.domain.Money;
import java.math.BigDecimal;

/** A percentage of the amount with a minimum, e.g. 1.5 % with a minimum of 1.00 EGP for mobile top-up. */
public record PercentageFee(BigDecimal percent, Money minimumFee) implements FeeStrategy {

    public PercentageFee {
        FeeRules.requirePercent(percent, "percent");
        FeeRules.requireNotNegative(minimumFee, "minimumFee");
    }

    @Override
    public Money feeFor(Money amount) {
        return amount.percentage(percent).max(minimumFee);
    }
}
