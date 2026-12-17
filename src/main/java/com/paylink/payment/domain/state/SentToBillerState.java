package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/** SentToBiller: waiting for the biller, which confirms, refuses or does not answer in time. */
final class SentToBillerState implements PaymentState {

    static final SentToBillerState INSTANCE = new SentToBillerState();

    private SentToBillerState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.SENT_TO_BILLER;
    }

    @Override
    public PaymentState confirm() {
        return CompletedState.INSTANCE;
    }

    @Override
    public PaymentState refuse() {
        return FailedState.INSTANCE;
    }

    @Override
    public PaymentState timeout() {
        return UnknownState.INSTANCE;
    }
}
