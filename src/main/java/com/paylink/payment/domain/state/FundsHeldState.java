package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** FundsHeld: the money is held in the wallet; next the payment goes to the biller. */
final class FundsHeldState implements PaymentState {

    static final FundsHeldState INSTANCE = new FundsHeldState();

    private FundsHeldState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.FUNDS_HELD;
    }

    @Override
    public PaymentState sendToBiller() {
        return SentToBillerState.INSTANCE;
    }
}
