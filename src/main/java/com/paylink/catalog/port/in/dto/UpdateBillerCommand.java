package com.paylink.catalog.port.in.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

/** FR-6: edit a biller's name or protocol. The code never changes. */
public record UpdateBillerCommand(@NotBlank String name, @NotBlank String protocol, UUID actorId) {
}
