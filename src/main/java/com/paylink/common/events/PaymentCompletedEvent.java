package com.paylink.common.events;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** The biller confirmed the payment; the hold became the final charge. */
public record PaymentCompletedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,
        String paymentReference,
        UUID payerUserId,
        String billerCode,
        Money amount,
        Money fee,
        boolean agentPayment) implements PaymentIntegrationEvent {

    public static PaymentCompletedEvent of(Instant occurredAt, String paymentReference, UUID payerUserId,
                                           String billerCode, Money amount, Money fee, boolean agentPayment) {
        return new PaymentCompletedEvent(UUID.randomUUID(), occurredAt, SCHEMA_VERSION, paymentReference,
                payerUserId, billerCode, amount, fee, agentPayment);
    }

    @Override
    public String routingKey() {
        return "payment.completed";
    }
}
