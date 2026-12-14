package com.paylink.fraud.port.in.dto;

import java.time.Duration;

import com.paylink.common.domain.Money;

/** The limits and velocity rule of brief section 2.6. */
public record LimitsView(
        Money basicDailyLimit,
        Money verifiedDailyLimit,
        Money minSinglePayment,
        Money maxSinglePayment,
        int velocityMaxPayments,
        Duration velocityWindow,
        Duration velocityBlockDuration) {
}
