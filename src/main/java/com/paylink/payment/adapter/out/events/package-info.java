/**
 * Implementation of PaymentEventPublisher: transactional outbox (payment.outbox_events) and the relay that sends
 * its rows to RabbitMQ (ADR-0002, Level 5).
 */
package com.paylink.payment.adapter.out.events;
