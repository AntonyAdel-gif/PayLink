package com.paylink.fraud.adapter.in.web;

import java.math.BigDecimal;
import java.time.Duration;

import jakarta.validation.constraints.NotNull;

import com.paylink.common.domain.Money;
import com.paylink.fraud.port.in.dto.LimitsView;

/**
 * Body of PUT /api/v1/admin/limits. Amounts are plain EGP numbers; the velocity window and block are in
 * seconds, e.g. {"velocityWindowSeconds": 60, "velocityBlockSeconds": 600}. All values are required.
 */
public record LimitsRequest(
        @NotNull BigDecimal basicDailyLimit,
        @NotNull BigDecimal verifiedDailyLimit,
        @NotNull BigDecimal minSinglePayment,
        @NotNull BigDecimal maxSinglePayment,
        @NotNull Integer velocityMaxPayments,
        @NotNull Long velocityWindowSeconds,
        @NotNull Long velocityBlockSeconds) {

    LimitsView toView() {
        return new LimitsView(Money.egp(basicDailyLimit), Money.egp(verifiedDailyLimit), Money.egp(minSinglePayment),
                Money.egp(maxSinglePayment), velocityMaxPayments, Duration.ofSeconds(velocityWindowSeconds),
                Duration.ofSeconds(velocityBlockSeconds));
    }
}
