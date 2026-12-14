package com.paylink.common.events;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** The biller refused the payment; the hold is about to be released. {@code reason} is shown to the customer. */
public record PaymentFailedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,
        String paymentReference,
        UUID payerUserId,
        String billerCode,
        Money amount,
        String reason) implements PaymentIntegrationEvent {

    public static PaymentFailedEvent of(Instant occurredAt, String paymentReference, UUID payerUserId,
                                        String billerCode, Money amount, String reason) {
        return new PaymentFailedEvent(UUID.randomUUID(), occurredAt, SCHEMA_VERSION, paymentReference,
                payerUserId, billerCode, amount, reason);
    }

    @Override
    public String routingKey() {
        return "payment.failed";
    }
}
