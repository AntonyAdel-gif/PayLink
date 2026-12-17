package com.paylink.payment.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.payment.port.in.ConfirmFromSettlementUseCase;

/**
 * Reconciliation found an Unknown payment in a settlement file as paid: complete it. Runs after
 * Reconciliation's transaction commits (in-process events, Level 4); Level 5 turns this into a RabbitMQ
 * listener for routing key {@value SettlementMatchedEvent#ROUTING_KEY}.
 */
@Component
class SettlementMatchedListener {

    private static final Logger LOG = LoggerFactory.getLogger(SettlementMatchedListener.class);

    private final ConfirmFromSettlementUseCase confirm;

    SettlementMatchedListener(ConfirmFromSettlementUseCase confirm) {
        this.confirm = confirm;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void onSettlementMatched(SettlementMatchedEvent event) {
        boolean changed = confirm.confirm(event);
        LOG.info("Settlement match for payment {}: {}", event.paymentReference(),
                changed ? "completed" : "no change");
    }
}
