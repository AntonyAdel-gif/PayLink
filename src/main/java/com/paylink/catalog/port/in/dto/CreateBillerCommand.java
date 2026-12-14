package com.paylink.catalog.port.in.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** FR-6: add a biller. */
public record CreateBillerCommand(
        @NotBlank String code,
        @NotBlank String name,
        @NotNull BillerCategory category,
        @NotBlank String protocol,
        UUID actorId) {
}
