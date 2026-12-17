package com.paylink.reconciliation.adapter.in.messaging;

import java.nio.charset.StandardCharsets;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.paylink.common.events.IntegrationEvent;
import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.common.messaging.EventTopology;
import com.paylink.reconciliation.port.in.RecordPaymentOutcomeUseCase;

/**
 * Receives completed, failed, unknown and refunded payment events from
 * {@value EventTopology#RECONCILIATION_QUEUE} and keeps Reconciliation's copy of payment outcomes.
 *
 * <p>A repeated delivery is ignored by the use case (recon.processed_events). A message that is not a valid payment
 * event goes straight to the dead-letter queue; any other failure is delivered again, up to
 * {@value EventTopology#MAX_DELIVERIES} times.
 */
@Component
class PaymentOutcomeListener {

    private final RecordPaymentOutcomeUseCase outcomes;

    PaymentOutcomeListener(RecordPaymentOutcomeUseCase outcomes) {
        this.outcomes = outcomes;
    }

    @RabbitListener(queues = EventTopology.RECONCILIATION_QUEUE)
    void onMessage(Message message) {
        outcomes.record(parse(message));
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
