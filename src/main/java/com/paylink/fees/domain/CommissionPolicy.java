package com.paylink.fees.domain;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.math.BigDecimal;

/** FR-17: an agent earns a percentage (40 %) of the service fee, rounded HALF_UP. */
public record CommissionPolicy(BigDecimal percentOfFee) {

    public CommissionPolicy {
        FeeRules.requirePercent(percentOfFee, "percentOfFee");
    }

    public Money commissionFor(Money fee) {
        if (fee.isNegative()) {
            throw new DomainException("INVALID_FEE", "fee must not be negative: " + fee);
        }
        return fee.percentage(percentOfFee);
    }
}
