package com.paylink.catalog.port.in.dto;

import java.util.List;
import java.util.UUID;

import com.paylink.common.domain.Money;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** FR-6: add a service to a biller. */
public record CreateServiceCommand(
        @NotNull UUID billerId,
        @NotBlank String name,
        @NotNull Money minAmount,
        @NotNull Money maxAmount,
        List<RequiredFieldView> requiredFields,
        UUID actorId) {

    public CreateServiceCommand {
        requiredFields = List.copyOf(requiredFields);
    }
}
