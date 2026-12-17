package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** Completed: the biller confirmed and the money was captured. Final. */
final class CompletedState implements PaymentState {

    static final CompletedState INSTANCE = new CompletedState();

    private CompletedState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.COMPLETED;
    }

    @Override
    public boolean isFinal() {
        return true;
    }
}
