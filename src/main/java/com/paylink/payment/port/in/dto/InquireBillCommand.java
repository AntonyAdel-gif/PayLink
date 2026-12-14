package com.paylink.payment.port.in.dto;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** FR-8: ask the biller what is owed. {@code fields} holds the service's required inputs, e.g. meterNumber. */
public record InquireBillCommand(@NotNull UUID serviceId, Map<String, String> fields) {

    public InquireBillCommand {
        fields = Map.copyOf(fields);
    }
}
