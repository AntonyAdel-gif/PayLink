package com.paylink.notifications.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;

import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.common.events.SettlementMatchedEvent;

/** The RabbitMQ listener: valid payment events reach the use case, bad messages go to the dead-letter queue. */
class PaymentEventListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final List<PaymentIntegrationEvent> handled = new ArrayList<>();
    private final PaymentEventListener listener = new PaymentEventListener(handled::add);

    @Test
    void aPaymentEventIsHandled() {
        PaymentCompletedEvent event = PaymentCompletedEvent.of(NOW, "PL-1", UUID.randomUUID(), "ELECTROCO",
                Money.egp("350.00"), Money.egp("2.50"), false);

        listener.onMessage(message(IntegrationEventJson.write(event)));

        assertThat(handled).containsExactly(event);
    }

    @Test
    void invalidJsonGoesToTheDeadLetterQueue() {
        assertThatThrownBy(() -> listener.onMessage(message("{not json")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void aSettlementEventIsNotAPaymentEvent() {
        String json = IntegrationEventJson.write(SettlementMatchedEvent.of(NOW, "PL-1", "ELECTROCO", "B-1",
                LocalDate.of(2026, 12, 17)));

        assertThatThrownBy(() -> listener.onMessage(message(json)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(handled).isEmpty();
    }

    @Test
    void anUnknownPayerGoesToTheDeadLetterQueue() {
        PaymentEventListener failing = new PaymentEventListener(e -> {
            throw new NotFoundException("User", e.payerUserId());
        });
        PaymentCompletedEvent event = PaymentCompletedEvent.of(NOW, "PL-2", UUID.randomUUID(), "ELECTROCO",
                Money.egp("350.00"), Money.egp("2.50"), false);

        assertThatThrownBy(() -> failing.onMessage(message(IntegrationEventJson.write(event))))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    private static Message message(String json) {
        return MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8)).build();
    }
}
