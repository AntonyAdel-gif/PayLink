package com.paylink.fees.adapter.in.web;

import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.FeeType;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Body of PUT /api/v1/admin/fee-rules/{serviceId}. Amounts are plain EGP numbers, e.g. {"type":"FIXED",
 * "fixedAmount":3.00}. Only the fields of the type are needed.
 */
public record FeeRuleRequest(
        @NotNull FeeType type,
        BigDecimal fixedAmount,
        BigDecimal percent,
        BigDecimal minimumFee,
        BigDecimal tierThreshold,
        BigDecimal lowFee,
        BigDecimal highFee) {

    FeeRuleView toView(UUID serviceId) {
        return new FeeRuleView(serviceId, type, egp(fixedAmount), percent, egp(minimumFee), egp(tierThreshold),
                egp(lowFee), egp(highFee));
    }

    private static Money egp(BigDecimal amount) {
        return amount == null ? null : Money.egp(amount);
    }
}
