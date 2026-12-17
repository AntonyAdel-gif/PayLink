package com.paylink.payment.domain.state;

import com.paylink.payment.domain.PaymentStatus;

/**
 * Unknown: the biller did not answer. The money stays held; only the biller's answer (re-query, callback or
 * settlement) ends it, and it is never refunded directly (hard case 2).
 */
final class UnknownState implements PaymentState {

    static final UnknownState INSTANCE = new UnknownState();

    private UnknownState() {
    }

    @Override
    public PaymentStatus status() {
        return PaymentStatus.UNKNOWN;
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
    public PaymentState requery() {
        return this;
    }
}
