package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** Refunded: the held money of a failed payment was returned to the wallet. Final. */
final class RefundedState implements PaymentState {

    static final RefundedState INSTANCE = new RefundedState();

    private RefundedState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.REFUNDED;
    }

    @Override
    public boolean isFinal() {
        return true;
    }
}
