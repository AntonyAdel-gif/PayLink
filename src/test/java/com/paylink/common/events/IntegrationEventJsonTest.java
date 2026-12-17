package com.paylink.common.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;

/** The JSON contract of ADR-0002: every event survives a round trip, and amounts are decimal strings. */
class IntegrationEventJsonTest {

    private static final Instant AT = Instant.parse("2026-12-15T10:42:07Z");
    private static final UUID PAYER = UUID.randomUUID();

    @Test
    void everyEventTypeSurvivesARoundTrip() {
        List<IntegrationEvent> events = List.of(
                PaymentCompletedEvent.of(AT, "PL-1", PAYER, "ELECTROCO", Money.egp("350.00"), Money.egp("2.50"),
                        true),
                PaymentFailedEvent.of(AT, "PL-2", PAYER, "AQUACO", Money.egp("10.00"), "amount above the bill"),
                PaymentRefundedEvent.of(AT, "PL-3", PAYER, "AQUACO", Money.egp("10.00"), Money.egp("12.50")),
                PaymentRejectedEvent.of(AT, "PL-4", PAYER, "ELECTROCO", Money.egp("4.00"), "below the minimum"),
                PaymentUnknownEvent.of(AT, "PL-5", PAYER, "ELECTROCO", Money.egp("350.00")),
                SettlementMatchedEvent.of(AT, "PL-5", "ELECTROCO", "ELC-9", LocalDate.of(2026, 12, 15)));

        for (IntegrationEvent event : events) {
            assertThat(IntegrationEventJson.read(IntegrationEventJson.write(event))).isEqualTo(event);
        }
    }

    @Test
    void amountsAreWrittenAsDecimalStrings() {
        String json = IntegrationEventJson.write(PaymentCompletedEvent.of(AT, "PL-1", PAYER, "ELECTROCO",
                Money.egp("350.00"), Money.egp("2.50"), false));

        assertThat(json).contains("\"amount\":\"350.00\"", "\"fee\":\"2.50\"", "\"currency\":\"EGP\"",
                "\"eventType\":\"PaymentCompleted\"", "\"schemaVersion\":1",
                "\"occurredAt\":\"2026-12-15T10:42:07Z\"");
    }

    @Test
    void routingKeysFollowTheTopology() {
        assertThat(IntegrationEventJson.routingKey(PaymentUnknownEvent.of(AT, "PL-5", PAYER, "ELECTROCO",
                Money.egp("1.00")))).isEqualTo("payment.unknown");
        assertThat(IntegrationEventJson.routingKey(SettlementMatchedEvent.of(AT, "PL-5", "ELECTROCO", null,
                LocalDate.of(2026, 12, 15)))).isEqualTo("settlement.matched");
    }

    @Test
    void unknownFieldsAreIgnored() {
        String json = IntegrationEventJson.write(PaymentUnknownEvent.of(AT, "PL-5", PAYER, "ELECTROCO",
                Money.egp("350.00")));
        String withExtra = json.replaceFirst("\\{", "{\"addedLater\":\"x\",");

        assertThat(IntegrationEventJson.read(withExtra)).isInstanceOf(PaymentUnknownEvent.class);
    }

    @Test
    void invalidMessagesAreRefused() {
        assertThatThrownBy(() -> IntegrationEventJson.read("not json")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> IntegrationEventJson.read("{\"eventType\":\"PaymentCompleted\"}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> IntegrationEventJson.read(
                "{\"eventId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"Nope\",\"occurredAt\":\"" + AT
                        + "\",\"paymentReference\":\"PL-1\",\"billerCode\":\"X\",\"payerUserId\":\"" + PAYER
                        + "\",\"amount\":\"1.00\"}"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
