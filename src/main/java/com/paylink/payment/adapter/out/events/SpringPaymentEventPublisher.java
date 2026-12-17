package com.paylink.payment.adapter.out.events;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.payment.port.out.PaymentEventPublisher;

/**
 * Publishes payment events as in-process Spring events (Level 4). Listeners must use
 * {@code @TransactionalEventListener} (after commit) so an event is only acted on if the payment change was
 * saved (ADR-0002). Level 5 replaces this adapter with the transactional outbox and RabbitMQ; the port and the
 * application services do not change.
 */
@Component
class SpringPaymentEventPublisher implements PaymentEventPublisher {

    private final ApplicationEventPublisher publisher;

    SpringPaymentEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(PaymentIntegrationEvent event) {
        publisher.publishEvent(event);
    }
}
