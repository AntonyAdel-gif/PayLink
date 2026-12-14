package com.paylink.catalog.port.in.dto;

import java.util.List;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** A service a biller offers (table catalog.services), with its amount limits and required fields (FR-7). */
public record ServiceView(
        UUID id,
        UUID billerId,
        String billerCode,
        String name,
        BillerCategory category,
        Money minAmount,
        Money maxAmount,
        boolean active,
        List<RequiredFieldView> requiredFields) {

    public ServiceView {
        requiredFields = List.copyOf(requiredFields);
    }
}
