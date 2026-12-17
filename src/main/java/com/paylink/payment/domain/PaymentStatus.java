package com.paylink.payment.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * The 8 states of a payment (brief section 2.5). This is the value saved in the database.
 *
 * <p>The allowed transitions are listed here for now. The State pattern classes in {@code domain.state}
 * (one class per state) will take over this rule without changing {@link Payment}'s public methods.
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

    /** The states this state may move to; every other transition is refused (FR-11). */
    public Set<PaymentStatus> allowedNext() {
        return switch (this) {
            case INITIATED -> EnumSet.of(FUNDS_HELD, REJECTED);
            case FUNDS_HELD -> EnumSet.of(SENT_TO_BILLER);
            case SENT_TO_BILLER -> EnumSet.of(COMPLETED, FAILED, UNKNOWN);
            case UNKNOWN -> EnumSet.of(COMPLETED, FAILED);
            case FAILED -> EnumSet.of(REFUNDED);
            case COMPLETED, REJECTED, REFUNDED -> EnumSet.noneOf(PaymentStatus.class);
        };
    }

    public boolean canMoveTo(PaymentStatus target) {
        return allowedNext().contains(target);
    }

    /** Completed, Rejected and Refunded never change again. */
    public boolean isFinal() {
        return allowedNext().isEmpty();
    }

    /** Payments in these states count toward the daily limit; Failed, Rejected and Refunded do not (US-18). */
    public boolean countsTowardDailyLimit() {
        return this == FUNDS_HELD || this == SENT_TO_BILLER || this == UNKNOWN || this == COMPLETED;
    }
}
