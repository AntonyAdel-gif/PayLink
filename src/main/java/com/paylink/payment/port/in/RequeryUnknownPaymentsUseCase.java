package com.paylink.payment.port.in;

/** FR-13: re-query payments in Unknown whose next retry time has come (after 1, 5 and 15 minutes). */
public interface RequeryUnknownPaymentsUseCase {

    /** @return how many payments were re-queried */
    int requeryDuePayments();
}
