package com.paylink.fees.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * The fee rule of one service. Only the fields of its {@code type} are set:
 * FIXED uses fixedAmount; PERCENTAGE uses percent and minimumFee; TIERED uses tierThreshold, lowFee, highFee.
 */
public record FeeRuleView(
        UUID serviceId,
        FeeType type,
        Money fixedAmount,
        BigDecimal percent,
        Money minimumFee,
        Money tierThreshold,
        Money lowFee,
        Money highFee) {
}
