package com.paylink.wallet.domain;

import java.util.Objects;

import com.paylink.common.domain.Money;

/**
 * FR-3, FR-5: balances are computed, never stored. {@code available} is the sum of all ledger entries and
 * {@code held} is the sum of the ACTIVE holds; a HOLD entry already took the held money out of available.
 */
public record Balance(Money available, Money held) {

    public Balance {
        Objects.requireNonNull(available, "available");
        Objects.requireNonNull(held, "held");
    }

    public Money total() {
        return available.add(held);
    }

    public boolean canCover(Money amount) {
        return !available.isLessThan(amount);
    }
}
