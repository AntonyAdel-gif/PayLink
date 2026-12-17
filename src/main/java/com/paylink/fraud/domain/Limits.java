package com.paylink.fraud.domain;

import java.time.Duration;
import java.util.Objects;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/**
 * The limits and velocity rule of brief section 2.6. An admin can change them (FR-24), so they are checked
 * here: a payment must always be possible within them.
 */
public record Limits(
        Money basicDailyLimit,
        Money verifiedDailyLimit,
        Money minSinglePayment,
        Money maxSinglePayment,
        int velocityMaxPayments,
        Duration velocityWindow,
        Duration velocityBlockDuration) {

    public static final String INVALID_LIMITS = "INVALID_LIMITS";

    public Limits {
        requirePositive(basicDailyLimit, "basic daily limit");
        requirePositive(verifiedDailyLimit, "verified daily limit");
        requirePositive(minSinglePayment, "minimum single payment");
        requirePositive(maxSinglePayment, "maximum single payment");
        if (minSinglePayment.isGreaterThan(maxSinglePayment)) {
            throw invalid("the minimum single payment " + minSinglePayment + " is above the maximum "
                    + maxSinglePayment);
        }
        if (velocityMaxPayments < 1) {
            throw invalid("the velocity rule must allow at least 1 payment, not " + velocityMaxPayments);
        }
        requirePositive(velocityWindow, "velocity window");
        requirePositive(velocityBlockDuration, "velocity block duration");
    }

    /** 5,000.00 EGP for Basic customers, 30,000.00 EGP for Verified customers (by default). */
    public Money dailyLimitFor(boolean verified) {
        return verified ? verifiedDailyLimit : basicDailyLimit;
    }

    /** A short text for audit records, e.g. "daily 5,000.00 EGP / 30,000.00 EGP, single 5.00 EGP to ...". */
    public String describe() {
        return "daily " + FraudText.money(basicDailyLimit) + " (basic) / " + FraudText.money(verifiedDailyLimit)
                + " (verified), single " + FraudText.money(minSinglePayment) + " to "
                + FraudText.money(maxSinglePayment) + ", velocity " + velocityMaxPayments + " payments in "
                + FraudText.seconds(velocityWindow) + ", block " + FraudText.duration(velocityBlockDuration);
    }

    private static void requirePositive(Money value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isNegative() || value.isZero()) {
            throw invalid("the " + name + " must be greater than 0, not " + value);
        }
    }

    private static void requirePositive(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isNegative() || value.isZero()) {
            throw invalid("the " + name + " must be longer than 0");
        }
    }

    private static DomainException invalid(String message) {
        return new DomainException(INVALID_LIMITS, message);
    }
}
