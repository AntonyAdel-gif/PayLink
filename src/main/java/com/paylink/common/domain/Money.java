package com.paylink.common.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * An exact amount of money in one currency, always with 2 decimal places.
 *
 * <p>All money in PayLink uses this type (brief section 2.6: "exact decimal types, never floating point").
 * The constructor rejects more than 2 decimal places instead of silently rounding them;
 * calculations that can produce more decimals (percentages) round explicitly with HALF_UP.
 */
public record Money(BigDecimal amount, String currency) implements Comparable<Money> {

    public static final String EGP = "EGP";
    public static final int SCALE = 2;
    public static final Money ZERO = egp("0.00");

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        if (currency.isBlank()) {
            throw new IllegalArgumentException("currency must not be blank");
        }
        if (amount.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException("money has at most " + SCALE + " decimal places: " + amount);
        }
        amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    /** Creates an amount in Egyptian pounds, for example {@code Money.egp("350.00")}. */
    public static Money egp(String amount) {
        return new Money(new BigDecimal(amount), EGP);
    }

    /** Creates an amount in Egyptian pounds. */
    public static Money egp(BigDecimal amount) {
        return new Money(amount, EGP);
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    /** Returns this amount with the sign flipped (used for ledger debits). */
    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    /**
     * Returns {@code percent} % of this amount, rounded HALF_UP to 2 decimals.
     * Example: 1.5 % of 100.00 is 1.50.
     */
    public Money percentage(BigDecimal percent) {
        Objects.requireNonNull(percent, "percent");
        BigDecimal result = amount.multiply(percent).divide(BigDecimal.valueOf(100), SCALE, RoundingMode.HALF_UP);
        return new Money(result, currency);
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    public boolean isLessThan(Money other) {
        return compareTo(other) < 0;
    }

    /** Returns the larger of the two amounts. */
    public Money max(Money other) {
        return compareTo(other) >= 0 ? this : other;
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount);
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("currency mismatch: " + currency + " vs " + other.currency);
        }
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
