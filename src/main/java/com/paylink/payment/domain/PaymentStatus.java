package com.paylink.payment.domain;

import com.paylink.payment.domain.state.PaymentState;

/**
 * The 8 states of a payment (brief section 2.5). This is the value saved in the database.
 *
 * <p>The allowed transitions are not listed here: each state's class in {@code domain.state} (State pattern)
 * holds them.
 */
public enum PaymentStatus {
    INITIATED,
    FUNDS_HELD,
    SENT_TO_BILLER,
    COMPLETED,
    FAILED,
    UNKNOWN,
    REJECTED,
    REFUNDED;

    /** Completed, Rejected and Refunded never change again. */
    public boolean isFinal() {
        return PaymentState.of(this).isFinal();
    }

    /** Payments in these states count toward the daily limit; Failed, Rejected and Refunded do not (US-18). */
    public boolean countsTowardDailyLimit() {
        return this == FUNDS_HELD || this == SENT_TO_BILLER || this == UNKNOWN || this == COMPLETED;
    }
}
