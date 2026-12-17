package com.paylink.payment.application;

import java.time.Instant;

import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.common.events.PaymentRefundedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.common.events.PaymentUnknownEvent;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentOrder;

/** Builds the integration event for the state a payment has just reached (ADR-0002). */
final class PaymentEvents {

    private PaymentEvents() {
    }

    static PaymentIntegrationEvent rejected(Payment p, Instant now) {
        PaymentOrder o = p.getOrder();
        return PaymentRejectedEvent.of(now, o.reference(), o.payerUserId(), o.billerCode(), o.amount(),
                p.getStatusReason());
    }

    static PaymentIntegrationEvent completed(Payment p, Instant now) {
        PaymentOrder o = p.getOrder();
        return PaymentCompletedEvent.of(now, o.reference(), o.payerUserId(), o.billerCode(), o.amount(), o.fee(),
                o.agentPayment());
    }

    static PaymentIntegrationEvent failed(Payment p, Instant now) {
        PaymentOrder o = p.getOrder();
        return PaymentFailedEvent.of(now, o.reference(), o.payerUserId(), o.billerCode(), o.amount(),
                p.getStatusReason());
    }

    static PaymentIntegrationEvent refunded(Payment p, Instant now) {
        PaymentOrder o = p.getOrder();
        return PaymentRefundedEvent.of(now, o.reference(), o.payerUserId(), o.billerCode(), o.amount(), o.total());
    }

    static PaymentIntegrationEvent unknown(Payment p, Instant now) {
        PaymentOrder o = p.getOrder();
        return PaymentUnknownEvent.of(now, o.reference(), o.payerUserId(), o.billerCode(), o.amount());
    }
}
