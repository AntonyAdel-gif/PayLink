package com.paylink.payment.adapter.out.events;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.paylink.common.messaging.EventTopology;

/**
 * Sends outbox rows to RabbitMQ (ADR-0002 section 3.2), every {@code paylink.outbox.relay-interval-ms} (500 ms).
 *
 * <p>Each row is published as a persistent message and marked sent only after RabbitMQ confirms it (publisher
 * confirms). If RabbitMQ is down or does not confirm in time, the row stays unsent and is tried again on the next
 * run, in the same order. Delivery is therefore at-least-once: a crash between the confirm and the commit sends a
 * row twice, so every consumer ignores an {@code eventId} it has already processed.
 */
@Component
class OutboxRelay {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxJpaRepository outbox;
    private final RabbitTemplate rabbit;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final int batchSize;
    private final Duration confirmTimeout;

    OutboxRelay(OutboxJpaRepository outbox, RabbitTemplate rabbit, TransactionTemplate transaction, Clock clock,
            @Value("${paylink.outbox.batch-size:100}") int batchSize,
            @Value("${paylink.outbox.confirm-timeout-ms:5000}") long confirmTimeoutMs) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.transaction = transaction;
        this.clock = clock;
        this.batchSize = batchSize;
        this.confirmTimeout = Duration.ofMillis(confirmTimeoutMs);
    }

    @Scheduled(fixedDelayString = "${paylink.outbox.relay-interval-ms:500}")
    void relay() {
        Integer sent = transaction.execute(status -> sendBatch());
        if (sent != null && sent > 0) {
            LOG.debug("Outbox relay sent {} event(s)", sent);
        }
    }

    /** Sends one batch; stops at the first failure so events keep their order. @return how many were sent */
    int sendBatch() {
        List<OutboxEventEntity> rows = outbox.lockUnsent(Limit.of(batchSize));
        if (rows.isEmpty()) {
            return 0;
        }
        List<CorrelationData> confirms = new ArrayList<>(rows.size());
        int published = 0;
        for (OutboxEventEntity row : rows) {
            CorrelationData correlation = new CorrelationData(row.getId().toString());
            try {
                rabbit.send(EventTopology.EXCHANGE, row.getRoutingKey(), toMessage(row), correlation);
            } catch (AmqpException ex) {
                row.markFailed("publish failed: " + ex.getMessage());
                LOG.warn("Outbox relay cannot reach RabbitMQ ({}); {} event(s) wait for the next run",
                        ex.getMessage(), rows.size() - published);
                break;
            }
            confirms.add(correlation);
            published++;
        }
        int sent = 0;
        for (int i = 0; i < confirms.size(); i++) {
            OutboxEventEntity row = rows.get(i);
            String failure = awaitConfirm(confirms.get(i));
            if (failure != null) {
                row.markFailed(failure);
                LOG.warn("Event {} ({}) not confirmed by RabbitMQ: {}", row.getId(), row.getEventType(), failure);
                break;
            }
            row.markSent(clock.instant());
            sent++;
        }
        return sent;
    }

    /** @return null if RabbitMQ confirmed the message, otherwise why not */
    private String awaitConfirm(CorrelationData correlation) {
        try {
            CorrelationData.Confirm confirm = correlation.getFuture()
                    .get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!confirm.ack()) {
                return "nack: " + confirm.reason();
            }
            if (correlation.getReturned() != null) {
                return "unroutable: " + correlation.getReturned().getReplyText();
            }
            return null;
        } catch (TimeoutException ex) {
            return "no confirm within " + confirmTimeout.toMillis() + " ms";
        } catch (ExecutionException ex) {
            return "confirm failed: " + ex.getCause();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "interrupted";
        }
    }

    private static Message toMessage(OutboxEventEntity row) {
        return MessageBuilder.withBody(row.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(row.getId().toString())
                .setType(row.getEventType())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
    }
}
