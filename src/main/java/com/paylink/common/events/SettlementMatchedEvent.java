package com.paylink.common.events;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Published by Reconciliation when a biller's settlement file lists a payment PayLink has in Unknown as paid.
 * Payment Processing consumes it and moves the payment Unknown -&gt; Completed (the only automatic
 * reconciliation transition). Routing key: settlement.matched.
 */
public record SettlementMatchedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,
        String paymentReference,
        String billerCode,
        String billerReference,
        LocalDate settlementDate) implements IntegrationEvent {

    public static final String ROUTING_KEY = "settlement.matched";

    public static SettlementMatchedEvent of(Instant occurredAt, String paymentReference, String billerCode,
                                            String billerReference, LocalDate settlementDate) {
        return new SettlementMatchedEvent(UUID.randomUUID(), occurredAt, SCHEMA_VERSION, paymentReference,
                billerCode, billerReference, settlementDate);
    }
}
