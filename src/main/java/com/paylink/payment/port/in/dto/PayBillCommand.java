package com.paylink.payment.port.in.dto;

import java.util.Map;
import java.util.UUID;

import com.paylink.common.domain.Money;
import jakarta.validation.constraints.NotNull;

/**
 * FR-9 / FR-17: pay a bill. {@code payerUserId} is the customer, or the agent paying for a customer;
 * the payer's wallet is charged.
 */
public record PayBillCommand(
        @NotNull UUID payerUserId,
        @NotNull UUID serviceId,
        Map<String, String> fields,
        @NotNull Money amount) {

    public PayBillCommand {
        fields = Map.copyOf(fields);
    }
}
