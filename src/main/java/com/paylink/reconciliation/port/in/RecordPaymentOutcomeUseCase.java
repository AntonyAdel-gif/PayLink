package com.paylink.reconciliation.port.in;

import com.paylink.common.events.PaymentIntegrationEvent;

/** Keeps Reconciliation's own copy of payment outcomes, fed by payment events (ADR-0003). */
public interface RecordPaymentOutcomeUseCase {

    void record(PaymentIntegrationEvent event);
}
