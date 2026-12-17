package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** Initiated: the payment was created; next the money is held or the payment is rejected. */
final class InitiatedState implements PaymentState {

    static final InitiatedState INSTANCE = new InitiatedState();

    private InitiatedState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.INITIATED;
    }

    @Override
    public PaymentState holdFunds() {
        return FundsHeldState.INSTANCE;
    }

    @Override
    public PaymentState reject() {
        return RejectedState.INSTANCE;
    }
}
