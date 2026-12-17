package com.paylink.common.messaging;

/**
 * Names of the RabbitMQ exchange, queues and routing keys (ADR-0002 section 3.2). The topology itself is declared
 * by {@link MessagingConfiguration}, so queues exist and keep events even before their consumer is running.
 */
public final class EventTopology {

    /** Topic exchange every integration event is published to. */
    public static final String EXCHANGE = "paylink.events";

    /** Direct exchange that receives messages a queue gave up on (dead letters). */
    public static final String DEAD_LETTER_EXCHANGE = "paylink.events.dlx";

    /** Notifications: every payment event ({@code payment.*}). */
    public static final String NOTIFICATIONS_QUEUE = "notifications.payment-events";

    /** Reconciliation: completed, failed, unknown and refunded payments. */
    public static final String RECONCILIATION_QUEUE = "reconciliation.payment-events";

    /** Payment: settlement matches published by Reconciliation. */
    public static final String PAYMENT_SETTLEMENT_QUEUE = "payment.settlement-events";

    /** A message is dead-lettered after this many failed deliveries. */
    public static final int MAX_DELIVERIES = 5;

    private EventTopology() {
    }

    /** The dead-letter queue of {@code queue}, e.g. notifications.payment-events.dlq. */
    public static String deadLetterQueue(String queue) {
        return queue + ".dlq";
    }
}
