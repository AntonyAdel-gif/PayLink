package com.paylink.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import com.paylink.common.domain.Money;

/**
 * The JSON contract of integration events on RabbitMQ (ADR-0002 section 3.2). Publishers and consumers both use
 * this class, so the wire format is defined in one place.
 *
 * <p>Amounts are decimal strings, never floating point. Fields are only added in a backward-compatible way;
 * a breaking change increases {@code schemaVersion}. Unknown fields are ignored when reading.
 */
public final class IntegrationEventJson {

    public static final String PAYMENT_COMPLETED = "PaymentCompleted";
    public static final String PAYMENT_FAILED = "PaymentFailed";
    public static final String PAYMENT_REFUNDED = "PaymentRefunded";
    public static final String PAYMENT_REJECTED = "PaymentRejected";
    public static final String PAYMENT_UNKNOWN = "PaymentUnknown";
    public static final String SETTLEMENT_MATCHED = "SettlementMatched";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private IntegrationEventJson() {
    }

    /** The {@code eventType} written in the JSON, e.g. PaymentCompleted. */
    public static String eventType(IntegrationEvent event) {
        return switch (event) {
            case PaymentCompletedEvent e -> PAYMENT_COMPLETED;
            case PaymentFailedEvent e -> PAYMENT_FAILED;
            case PaymentRefundedEvent e -> PAYMENT_REFUNDED;
            case PaymentRejectedEvent e -> PAYMENT_REJECTED;
            case PaymentUnknownEvent e -> PAYMENT_UNKNOWN;
            case SettlementMatchedEvent e -> SETTLEMENT_MATCHED;
            default -> throw new IllegalArgumentException("unsupported event " + event.getClass().getName());
        };
    }

    /** The RabbitMQ routing key of the event, e.g. payment.completed. */
    public static String routingKey(IntegrationEvent event) {
        return switch (event) {
            case PaymentIntegrationEvent e -> e.routingKey();
            case SettlementMatchedEvent e -> SettlementMatchedEvent.ROUTING_KEY;
            default -> throw new IllegalArgumentException("unsupported event " + event.getClass().getName());
        };
    }

    public static String write(IntegrationEvent event) {
        ObjectNode node = JSON.createObjectNode();
        node.put("eventId", event.eventId().toString());
        node.put("eventType", eventType(event));
        node.put("schemaVersion", event.schemaVersion());
        node.put("occurredAt", event.occurredAt().toString());
        switch (event) {
            case PaymentIntegrationEvent e -> writePayment(node, e);
            case SettlementMatchedEvent e -> {
                node.put("paymentReference", e.paymentReference());
                node.put("billerCode", e.billerCode());
                node.put("billerReference", e.billerReference());
                node.put("settlementDate", e.settlementDate().toString());
            }
            default -> throw new IllegalArgumentException("unsupported event " + event.getClass().getName());
        }
        return JSON.writeValueAsString(node);
    }

    /** @throws IllegalArgumentException if the JSON is not a known event */
    public static IntegrationEvent read(String json) {
        JsonNode n;
        try {
            n = JSON.readTree(json);
        } catch (JacksonException ex) {
            throw new IllegalArgumentException("not valid JSON: " + ex.getOriginalMessage(), ex);
        }
        String type = text(n, "eventType");
        UUID eventId = UUID.fromString(text(n, "eventId"));
        Instant occurredAt = Instant.parse(text(n, "occurredAt"));
        int version = n.path("schemaVersion").asInt(IntegrationEvent.SCHEMA_VERSION);
        String reference = text(n, "paymentReference");
        String biller = text(n, "billerCode");
        if (SETTLEMENT_MATCHED.equals(type)) {
            return new SettlementMatchedEvent(eventId, occurredAt, version, reference, biller,
                    optionalText(n, "billerReference"), LocalDate.parse(text(n, "settlementDate")));
        }
        UUID payer = UUID.fromString(text(n, "payerUserId"));
        Money amount = money(n, "amount");
        return switch (type) {
            case PAYMENT_COMPLETED -> new PaymentCompletedEvent(eventId, occurredAt, version, reference, payer, biller,
                    amount, money(n, "fee"), n.path("agentPayment").asBoolean(false));
            case PAYMENT_FAILED -> new PaymentFailedEvent(eventId, occurredAt, version, reference, payer, biller,
                    amount, optionalText(n, "reason"));
            case PAYMENT_REFUNDED -> new PaymentRefundedEvent(eventId, occurredAt, version, reference, payer, biller,
                    amount, money(n, "refundedTotal"));
            case PAYMENT_REJECTED -> new PaymentRejectedEvent(eventId, occurredAt, version, reference, payer, biller,
                    amount, optionalText(n, "reason"));
            case PAYMENT_UNKNOWN -> new PaymentUnknownEvent(eventId, occurredAt, version, reference, payer, biller,
                    amount);
            default -> throw new IllegalArgumentException("unknown eventType: " + type);
        };
    }

    private static void writePayment(ObjectNode node, PaymentIntegrationEvent e) {
        node.put("paymentReference", e.paymentReference());
        node.put("payerUserId", e.payerUserId().toString());
        node.put("billerCode", e.billerCode());
        node.put("amount", e.amount().amount().toPlainString());
        node.put("currency", e.amount().currency());
        switch (e) {
            case PaymentCompletedEvent c -> {
                node.put("fee", c.fee().amount().toPlainString());
                node.put("agentPayment", c.agentPayment());
            }
            case PaymentFailedEvent f -> node.put("reason", f.reason());
            case PaymentRefundedEvent r -> node.put("refundedTotal", r.refundedTotal().amount().toPlainString());
            case PaymentRejectedEvent r -> node.put("reason", r.reason());
            case PaymentUnknownEvent u -> {
                // no extra fields
            }
        }
    }

    private static String text(JsonNode node, String field) {
        String value = optionalText(node, field);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("missing field: " + field);
        }
        return value;
    }

    private static String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private static Money money(JsonNode node, String field) {
        String currency = node.path("currency").asString(Money.EGP);
        return new Money(new BigDecimal(text(node, field)), currency);
    }
}
