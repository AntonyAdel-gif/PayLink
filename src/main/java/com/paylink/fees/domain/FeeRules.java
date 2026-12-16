package com.paylink.fees.domain;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.math.BigDecimal;
import java.util.Objects;

/** Shared checks for fee values. */
final class FeeRules {

    static final String INVALID_FEE_RULE = "INVALID_FEE_RULE";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private FeeRules() {
    }

    static Money requireNotNegative(Money value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isNegative()) {
            throw new DomainException(INVALID_FEE_RULE, name + " must not be negative: " + value);
        }
        return value;
    }

    static BigDecimal requirePercent(BigDecimal percent, String name) {
        Objects.requireNonNull(percent, name);
        if (percent.signum() < 0 || percent.compareTo(HUNDRED) > 0) {
            throw new DomainException(INVALID_FEE_RULE, name + " must be between 0 and 100: " + percent);
        }
        return percent;
    }
}
