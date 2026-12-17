package com.paylink.common.messaging;

import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the RabbitMQ topology of ADR-0002 on startup (RabbitAdmin does it when the first connection opens).
 *
 * <p>Queues are durable quorum queues. A consumer that throws gets the message again; after
 * {@value EventTopology#MAX_DELIVERIES} deliveries it moves to the queue's {@code .dlq}, so one bad message never
 * blocks the others.
 */
@Configuration
public class MessagingConfiguration {

    @Bean
    Declarables paylinkEventTopology() {
        TopicExchange events = ExchangeBuilder.topicExchange(EventTopology.EXCHANGE).durable(true).build();
        DirectExchange deadLetters = ExchangeBuilder.directExchange(EventTopology.DEAD_LETTER_EXCHANGE)
                .durable(true).build();
        List<Declarable> all = new ArrayList<>(List.of(events, deadLetters));

        addQueue(all, events, deadLetters, EventTopology.NOTIFICATIONS_QUEUE, "payment.*");
        addQueue(all, events, deadLetters, EventTopology.RECONCILIATION_QUEUE, "payment.completed",
                "payment.failed", "payment.unknown", "payment.refunded");
        addQueue(all, events, deadLetters, EventTopology.PAYMENT_SETTLEMENT_QUEUE, "settlement.matched");
        return new Declarables(all);
    }

    private static void addQueue(List<Declarable> all, TopicExchange events, DirectExchange deadLetters,
            String name, String... routingKeys) {
        String dlqName = EventTopology.deadLetterQueue(name);
        Queue queue = QueueBuilder.durable(name).quorum()
                .deliveryLimit(EventTopology.MAX_DELIVERIES)
                .deadLetterExchange(EventTopology.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(dlqName)
                .build();
        Queue dlq = QueueBuilder.durable(dlqName).quorum().build();
        all.add(queue);
        all.add(dlq);
        all.add(BindingBuilder.bind(dlq).to(deadLetters).with(dlqName));
        for (String key : routingKeys) {
            Binding binding = BindingBuilder.bind(queue).to(events).with(key);
            all.add(binding);
        }
    }
}
