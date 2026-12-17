package com.paylink.payment.adapter.out.events;

import java.time.Clock;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.payment.port.out.PaymentEventPublisher;

/**
 * Transactional outbox (ADR-0002, Level 5): the event is written to {@code payment.outbox_events} in the caller's
 * transaction, so it exists if and only if the payment change committed. {@link OutboxRelay} sends it to RabbitMQ
 * afterwards. Nothing here talks to RabbitMQ, so a broker outage never fails or slows a payment.
 *
 * <p>Replaces the in-process Spring event publisher; the port and the application services did not change.
 */
@Component
class OutboxPaymentEventPublisher implements PaymentEventPublisher {

    private final OutboxJpaRepository outbox;
    private final Clock clock;

    OutboxPaymentEventPublisher(OutboxJpaRepository outbox, Clock clock) {
        this.outbox = outbox;
        this.clock = clock;
    }

    /** Must run inside the payment's transaction; without one there is nothing to be atomic with. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(PaymentIntegrationEvent event) {
        outbox.save(new OutboxEventEntity(event.eventId(), IntegrationEventJson.eventType(event),
                IntegrationEventJson.routingKey(event), IntegrationEventJson.write(event), clock.instant()));
    }
}
