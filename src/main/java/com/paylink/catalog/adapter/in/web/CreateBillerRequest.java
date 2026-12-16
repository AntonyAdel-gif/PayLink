package com.paylink.catalog.adapter.in.web;

import com.paylink.catalog.port.in.dto.BillerCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Body of POST /api/v1/admin/billers. */
public record CreateBillerRequest(
        @NotBlank String code,
        @NotBlank String name,
        @NotNull BillerCategory category,
        @NotBlank String protocol) {
}
