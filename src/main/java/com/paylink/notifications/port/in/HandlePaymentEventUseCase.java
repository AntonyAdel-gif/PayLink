package com.paylink.notifications.port.in;

import com.paylink.common.events.PaymentIntegrationEvent;

/** FR-22: send SMS and push messages for a payment outcome. Duplicate events are ignored. */
public interface HandlePaymentEventUseCase {

    void handle(PaymentIntegrationEvent event);
}
