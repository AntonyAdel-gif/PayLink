/**
 * Implementations of PaymentEventPublisher: in-process Spring events first, then transactional outbox + RabbitMQ
 * (ADR-0002).
 */
package com.paylink.payment.adapter.out.events;
