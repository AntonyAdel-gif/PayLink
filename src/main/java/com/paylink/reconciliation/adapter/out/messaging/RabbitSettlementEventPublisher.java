package com.paylink.reconciliation.adapter.out.messaging;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.common.messaging.EventTopology;
import com.paylink.reconciliation.port.out.SettlementEventPublisher;

/**
 * Sends {@code settlement.matched} to RabbitMQ and waits until the broker confirms it, so a run is only saved when
 * Payment Processing will get the event. The JSON contract is {@link IntegrationEventJson}.
 */
@Component
class RabbitSettlementEventPublisher implements SettlementEventPublisher {

    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final RabbitTemplate rabbit;

    RabbitSettlementEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void publish(SettlementMatchedEvent event) {
        CorrelationData correlation = new CorrelationData(event.eventId().toString());
        rabbit.send(EventTopology.EXCHANGE, SettlementMatchedEvent.ROUTING_KEY, toMessage(event), correlation);
        CorrelationData.Confirm confirm;
        try {
            confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while sending settlement event " + event.eventId(), ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new IllegalStateException("RabbitMQ did not confirm settlement event " + event.eventId(), ex);
        }
        if (!confirm.ack() || correlation.getReturned() != null) {
            throw new IllegalStateException("RabbitMQ refused settlement event " + event.eventId());
        }
    }

    private static Message toMessage(SettlementMatchedEvent event) {
        return MessageBuilder.withBody(IntegrationEventJson.write(event).getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(event.eventId().toString())
                .setType(IntegrationEventJson.eventType(event))
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
    }
}
