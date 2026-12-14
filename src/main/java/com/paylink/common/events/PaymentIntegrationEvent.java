package com.paylink.common.events;

import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * An event published by Payment Processing when a payment reaches an outcome customers or
 * Reconciliation care about. Consumed by Notifications and Reconciliation.
 *
 * <p>RabbitMQ routing keys (ADR-0002): payment.completed, payment.failed, payment.refunded,
 * payment.rejected, payment.unknown.
 */
public sealed interface PaymentIntegrationEvent extends IntegrationEvent
        permits PaymentCompletedEvent, PaymentFailedEvent, PaymentRefundedEvent,
                PaymentRejectedEvent, PaymentUnknownEvent {

    String paymentReference();

    /** The user who paid: the customer, or the agent for an agent payment. */
    UUID payerUserId();

    String billerCode();

    /** Bill amount, without the fee. */
    Money amount();

    /** RabbitMQ routing key of this event type. */
    String routingKey();
}
