package com.paylink.notifications.adapter.in.messaging;

import java.nio.charset.StandardCharsets;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.paylink.common.domain.NotFoundException;
import com.paylink.common.events.IntegrationEvent;
import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.common.messaging.EventTopology;
import com.paylink.notifications.port.in.HandlePaymentEventUseCase;

/**
 * Receives every payment event ({@code payment.*}) from {@value EventTopology#NOTIFICATIONS_QUEUE}.
 *
 * <p>A repeated delivery is ignored by the use case (notify.processed_events). A message that is not a valid
 * payment event, or names a user that does not exist, goes straight to the dead-letter queue; any other failure is
 * delivered again, up to {@value EventTopology#MAX_DELIVERIES} times. A failed SMS is not such a failure: it is
 * recorded and retried by the Notifications module itself.
 */
@Component
class PaymentEventListener {

    private final HandlePaymentEventUseCase notifications;

    PaymentEventListener(HandlePaymentEventUseCase notifications) {
        this.notifications = notifications;
    }

    @RabbitListener(queues = EventTopology.NOTIFICATIONS_QUEUE)
    void onMessage(Message message) {
        PaymentIntegrationEvent event = parse(message);
        try {
            notifications.handle(event);
        } catch (NotFoundException ex) {
            throw new AmqpRejectAndDontRequeueException("payer of " + event.paymentReference() + " not found", ex);
        }
    }

    static PaymentIntegrationEvent parse(Message message) {
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            IntegrationEvent event = IntegrationEventJson.read(json);
            if (event instanceof PaymentIntegrationEvent payment) {
                return payment;
            }
            throw new AmqpRejectAndDontRequeueException("not a payment event: " + event.getClass().getSimpleName());
        } catch (IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("invalid payment event: " + ex.getMessage(), ex);
        }
    }
}
