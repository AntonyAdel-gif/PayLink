package com.paylink.fraud.adapter.in.web;

import com.paylink.common.domain.Money;
import com.paylink.fraud.port.in.dto.LimitsView;

/** The limits as the API shows them: the same shape as {@link LimitsRequest}, durations in seconds. */
public record LimitsResponse(
        Money basicDailyLimit,
        Money verifiedDailyLimit,
        Money minSinglePayment,
        Money maxSinglePayment,
        int velocityMaxPayments,
        long velocityWindowSeconds,
        long velocityBlockSeconds) {

    static LimitsResponse of(LimitsView view) {
        return new LimitsResponse(view.basicDailyLimit(), view.verifiedDailyLimit(), view.minSinglePayment(),
                view.maxSinglePayment(), view.velocityMaxPayments(), view.velocityWindow().toSeconds(),
                view.velocityBlockDuration().toSeconds());
    }
}
