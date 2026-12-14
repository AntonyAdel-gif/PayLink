package com.paylink.common.events;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** The held money of a failed payment was returned to the wallet. */
public record PaymentRefundedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,
        String paymentReference,
        UUID payerUserId,
        String billerCode,
        Money amount,
        Money refundedTotal) implements PaymentIntegrationEvent {

    public static PaymentRefundedEvent of(Instant occurredAt, String paymentReference, UUID payerUserId,
                                          String billerCode, Money amount, Money refundedTotal) {
        return new PaymentRefundedEvent(UUID.randomUUID(), occurredAt, SCHEMA_VERSION, paymentReference,
                payerUserId, billerCode, amount, refundedTotal);
    }

    @Override
    public String routingKey() {
        return "payment.refunded";
    }
}
