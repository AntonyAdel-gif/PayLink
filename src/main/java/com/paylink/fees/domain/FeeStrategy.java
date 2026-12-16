package com.paylink.fees.domain;

import com.paylink.common.domain.Money;

/**
 * Strategy pattern: how the service fee of one payment is calculated (brief section 2.6).
 * A new fee rule is a new implementation; the callers do not change.
 */
public sealed interface FeeStrategy permits FixedFee, PercentageFee, TieredFee {

    /** Returns the fee for a payment of {@code amount}, without any promotion. */
    Money feeFor(Money amount);
}
