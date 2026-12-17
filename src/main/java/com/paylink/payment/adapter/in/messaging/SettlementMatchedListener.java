package com.paylink.payment.adapter.in.messaging;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.paylink.common.events.IntegrationEvent;
import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.common.messaging.EventTopology;
import com.paylink.payment.port.in.ConfirmFromSettlementUseCase;

/**
 * Reconciliation found an Unknown payment in a settlement file as paid ({@code settlement.matched}): complete it.
 *
 * <p>A repeated delivery is harmless: only an Unknown payment can be confirmed, so the second one changes nothing.
 * A message that is not a valid settlement event goes straight to the dead-letter queue; any other failure is
 * delivered again, up to {@value EventTopology#MAX_DELIVERIES} times.
 */
@Component
class SettlementMatchedListener {

    private static final Logger LOG = LoggerFactory.getLogger(SettlementMatchedListener.class);

    private final ConfirmFromSettlementUseCase confirm;

    SettlementMatchedListener(ConfirmFromSettlementUseCase confirm) {
        this.confirm = confirm;
    }

    @RabbitListener(queues = EventTopology.PAYMENT_SETTLEMENT_QUEUE)
    void onMessage(Message message) {
        SettlementMatchedEvent event = parse(message);
        boolean changed = confirm.confirm(event);
        LOG.info("Settlement match {} for payment {}: {}", event.eventId(), event.paymentReference(),
                changed ? "completed" : "no change");
    }

    private static SettlementMatchedEvent parse(Message message) {
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            IntegrationEvent event = IntegrationEventJson.read(json);
            if (event instanceof SettlementMatchedEvent matched) {
                return matched;
            }
            throw new AmqpRejectAndDontRequeueException("not a settlement event: " + event.getClass().getSimpleName());
        } catch (IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("invalid settlement event: " + ex.getMessage(), ex);
        }
    }
}
