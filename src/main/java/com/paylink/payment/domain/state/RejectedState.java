package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** Rejected: a limit or fraud rule failed, or the wallet had too little money. Final. */
final class RejectedState implements PaymentState {

    static final RejectedState INSTANCE = new RejectedState();

    private RejectedState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.REJECTED;
    }

    @Override
    public boolean isFinal() {
        return true;
    }
}
