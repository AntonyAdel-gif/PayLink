package com.paylink.common.events;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** The biller did not answer in time; the money stays held and the customer is told it is being processed. */
public record PaymentUnknownEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,
        String paymentReference,
        UUID payerUserId,
        String billerCode,
        Money amount) implements PaymentIntegrationEvent {

    public static PaymentUnknownEvent of(Instant occurredAt, String paymentReference, UUID payerUserId,
                                         String billerCode, Money amount) {
        return new PaymentUnknownEvent(UUID.randomUUID(), occurredAt, SCHEMA_VERSION, paymentReference,
                payerUserId, billerCode, amount);
    }

    @Override
    public String routingKey() {
        return "payment.unknown";
    }
}
