package com.paylink.reconciliation.port.out;

import com.paylink.common.events.SettlementMatchedEvent;

/** Sends settlement.matched to Payment Processing (ADR-0002). */
public interface SettlementEventPublisher {

    /** @throws IllegalStateException if the broker did not accept the event */
    void publish(SettlementMatchedEvent event);
}
