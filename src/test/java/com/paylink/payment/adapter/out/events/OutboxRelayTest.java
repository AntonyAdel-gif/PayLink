package com.paylink.payment.adapter.out.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.support.TransactionTemplate;

import com.paylink.common.messaging.EventTopology;

/** The relay marks a row sent only after RabbitMQ confirms it, and keeps the order when something fails. */
class OutboxRelayTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final OutboxJpaRepository outbox = mock(OutboxJpaRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final Deque<Boolean> acks = new ArrayDeque<>();
    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        relay = new OutboxRelay(outbox, rabbit, mock(TransactionTemplate.class), Clock.fixed(NOW, ZoneOffset.UTC),
                100, 200);
        doAnswer(inv -> {
            CorrelationData correlation = inv.getArgument(3);
            Boolean ack = acks.poll();
            if (ack != null) {
                correlation.getFuture().complete(new CorrelationData.Confirm(ack, ack ? null : "queue full"));
            }
            return null;
        }).when(rabbit).send(eq(EventTopology.EXCHANGE), anyString(), any(Message.class), any(CorrelationData.class));
    }

    private static OutboxEventEntity row(String type) {
        return new OutboxEventEntity(UUID.randomUUID(), type, "payment.completed", "{}", NOW);
    }

    @Test
    void confirmedRowsAreMarkedSent() {
        List<OutboxEventEntity> rows = List.of(row("PaymentCompleted"), row("PaymentFailed"));
        when(outbox.lockUnsent(any(Limit.class))).thenReturn(rows);
        acks.add(true);
        acks.add(true);

        assertThat(relay.sendBatch()).isEqualTo(2);
        assertThat(rows).allSatisfy(r -> assertThat(r.getSentAt()).isEqualTo(NOW));
    }

    @Test
    void nackStopsTheBatchSoOrderIsKept() {
        List<OutboxEventEntity> rows = List.of(row("A"), row("B"), row("C"));
        when(outbox.lockUnsent(any(Limit.class))).thenReturn(rows);
        acks.add(true);
        acks.add(false);
        acks.add(true);

        assertThat(relay.sendBatch()).isEqualTo(1);
        assertThat(rows.get(0).getSentAt()).isNotNull();
        assertThat(rows.get(1).getSentAt()).isNull();
        assertThat(rows.get(1).getLastError()).contains("nack");
        assertThat(rows.get(2).getSentAt()).isNull();
    }

    @Test
    void missingConfirmLeavesTheRowUnsent() {
        List<OutboxEventEntity> rows = List.of(row("A"));
        when(outbox.lockUnsent(any(Limit.class))).thenReturn(rows);

        assertThat(relay.sendBatch()).isZero();
        assertThat(rows.getFirst().getSentAt()).isNull();
        assertThat(rows.getFirst().getLastError()).contains("no confirm");
    }

    @Test
    void brokerDownLeavesEveryRowUnsent() {
        List<OutboxEventEntity> rows = List.of(row("A"), row("B"));
        when(outbox.lockUnsent(any(Limit.class))).thenReturn(rows);
        doThrow(new AmqpConnectException(new java.net.ConnectException("refused")))
                .when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));

        assertThat(relay.sendBatch()).isZero();
        assertThat(rows).allSatisfy(r -> assertThat(r.getSentAt()).isNull());
        assertThat(rows.getFirst().getAttempts()).isEqualTo(1);
    }

    @Test
    void nothingToSendDoesNothing() {
        when(outbox.lockUnsent(any(Limit.class))).thenReturn(List.of());

        assertThat(relay.sendBatch()).isZero();
    }
}
