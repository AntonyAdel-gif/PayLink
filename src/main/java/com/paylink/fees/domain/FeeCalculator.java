package com.paylink.fees.domain;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;

/** FR-16: the fee of one payment. A promotion of the biller on that day makes it 0. */
public class FeeCalculator {

    public Money calculate(FeeStrategy strategy, Money amount, UUID billerId, LocalDate date,
            Collection<Promotion> promotions) {
        if (amount.isNegative() || amount.isZero()) {
            throw new DomainException("INVALID_AMOUNT", "amount must be greater than 0: " + amount);
        }
        boolean free = promotions.stream().anyMatch(promotion -> promotion.appliesTo(billerId, date));
        return free ? Money.ZERO : strategy.feeFor(amount);
    }
}
