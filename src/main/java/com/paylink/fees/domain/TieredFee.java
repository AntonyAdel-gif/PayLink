package com.paylink.fees.domain;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.util.Objects;

/** Two tiers, e.g. 2.00 EGP up to and including 200.00 EGP and 4.00 EGP above it for internet. */
public record TieredFee(Money threshold, Money lowFee, Money highFee) implements FeeStrategy {

    public TieredFee {
        Objects.requireNonNull(threshold, "threshold");
        if (threshold.isNegative() || threshold.isZero()) {
            throw new DomainException(FeeRules.INVALID_FEE_RULE, "threshold must be greater than 0: " + threshold);
        }
        FeeRules.requireNotNegative(lowFee, "lowFee");
        FeeRules.requireNotNegative(highFee, "highFee");
    }

    @Override
    public Money feeFor(Money amount) {
        return amount.isGreaterThan(threshold) ? highFee : lowFee;
    }
}
