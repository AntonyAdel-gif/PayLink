package com.paylink.fraud.adapter.out.persistence;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The only row of fraud.limits: the limits an admin set. Amounts in EGP, durations in seconds. */
@Entity
@Table(schema = "fraud", name = "limits")
public class LimitsEntity {

    static final int ONLY_ROW = 1;

    @Id
    private int id;

    @Column(name = "basic_daily_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal basicDailyLimit;

    @Column(name = "verified_daily_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal verifiedDailyLimit;

    @Column(name = "min_single_payment", nullable = false, precision = 19, scale = 2)
    private BigDecimal minSinglePayment;

    @Column(name = "max_single_payment", nullable = false, precision = 19, scale = 2)
    private BigDecimal maxSinglePayment;

    @Column(name = "velocity_max_payments", nullable = false)
    private int velocityMaxPayments;

    @Column(name = "velocity_window_seconds", nullable = false)
    private long velocityWindowSeconds;

    @Column(name = "velocity_block_seconds", nullable = false)
    private long velocityBlockSeconds;

    protected LimitsEntity() {
    }

    LimitsEntity(BigDecimal basicDailyLimit, BigDecimal verifiedDailyLimit, BigDecimal minSinglePayment,
            BigDecimal maxSinglePayment, int velocityMaxPayments, long velocityWindowSeconds,
            long velocityBlockSeconds) {
        this.id = ONLY_ROW;
        this.basicDailyLimit = basicDailyLimit;
        this.verifiedDailyLimit = verifiedDailyLimit;
        this.minSinglePayment = minSinglePayment;
        this.maxSinglePayment = maxSinglePayment;
        this.velocityMaxPayments = velocityMaxPayments;
        this.velocityWindowSeconds = velocityWindowSeconds;
        this.velocityBlockSeconds = velocityBlockSeconds;
    }

    BigDecimal getBasicDailyLimit() {
        return basicDailyLimit;
    }

    BigDecimal getVerifiedDailyLimit() {
        return verifiedDailyLimit;
    }

    BigDecimal getMinSinglePayment() {
        return minSinglePayment;
    }

    BigDecimal getMaxSinglePayment() {
        return maxSinglePayment;
    }

    int getVelocityMaxPayments() {
        return velocityMaxPayments;
    }

    long getVelocityWindowSeconds() {
        return velocityWindowSeconds;
    }

    long getVelocityBlockSeconds() {
        return velocityBlockSeconds;
    }
}
