package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** Failed: the biller refused; next the held money is returned to the wallet. */
final class FailedState implements PaymentState {

    static final FailedState INSTANCE = new FailedState();

    private FailedState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.FAILED;
    }

    @Override
    public PaymentState refund() {
        return RefundedState.INSTANCE;
    }
}
