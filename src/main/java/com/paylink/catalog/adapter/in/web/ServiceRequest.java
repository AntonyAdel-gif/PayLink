package com.paylink.catalog.adapter.in.web;

import com.paylink.catalog.port.in.dto.RequiredFieldView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Body of POST /api/v1/admin/services (billerId required) and PUT /api/v1/admin/services/{serviceId}
 * (billerId ignored). Amounts are plain EGP numbers, e.g. "minAmount": 5.00.
 */
public record ServiceRequest(
        UUID billerId,
        @NotBlank String name,
        @NotNull BigDecimal minAmount,
        @NotNull BigDecimal maxAmount,
        List<RequiredFieldView> requiredFields) {

    List<RequiredFieldView> fieldsOrEmpty() {
        return requiredFields == null ? List.of() : requiredFields;
    }
}
