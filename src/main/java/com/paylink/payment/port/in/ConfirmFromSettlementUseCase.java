package com.paylink.payment.port.in;

import com.paylink.common.events.SettlementMatchedEvent;

/**
 * The settlement file lists an Unknown payment as paid: move it Unknown -&gt; Completed.
 * The only automatic reconciliation transition; duplicates of the same event are ignored.
 */
public interface ConfirmFromSettlementUseCase {

    /** @return true if the payment changed state */
    boolean confirm(SettlementMatchedEvent event);
}
