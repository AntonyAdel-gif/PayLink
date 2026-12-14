package com.paylink.common.events;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** The payment was rejected before any money was held (fraud check or insufficient funds). */
public record PaymentRejectedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,
        String paymentReference,
        UUID payerUserId,
        String billerCode,
        Money amount,
        String reason) implements PaymentIntegrationEvent {

    public static PaymentRejectedEvent of(Instant occurredAt, String paymentReference, UUID payerUserId,
                                          String billerCode, Money amount, String reason) {
        return new PaymentRejectedEvent(UUID.randomUUID(), occurredAt, SCHEMA_VERSION, paymentReference,
                payerUserId, billerCode, amount, reason);
    }

    @Override
    public String routingKey() {
        return "payment.rejected";
    }
}
