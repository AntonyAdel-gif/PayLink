package com.paylink.payment.port.out;

import com.paylink.common.events.PaymentIntegrationEvent;

/**
 * Publishes payment events to the modules that listen (Notifications, Reconciliation).
 * Owned by Payment, so Payment never depends on its listeners (ADR-0001 rule 2).
 * Must only deliver the event if the caller's transaction commits (ADR-0002).
 */
public interface PaymentEventPublisher {

    void publish(PaymentIntegrationEvent event);
}
