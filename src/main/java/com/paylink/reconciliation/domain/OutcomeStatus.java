package com.paylink.reconciliation.domain;

/**
 * What Reconciliation knows about a payment, from the payment events it received (ADR-0003: its own copy).
 *
 * <p>Events can arrive in any order, so a status only moves forward: Unknown, then Failed, then Refunded; or
 * Unknown, then Completed. Completed and Refunded are final. Rejected payments never reached a biller and are not
 * kept.
 */
public enum OutcomeStatus {

    UNKNOWN(0),
    FAILED(1),
    REFUNDED(2),
    COMPLETED(2);

    private final int rank;

    OutcomeStatus(int rank) {
        this.rank = rank;
    }

    /** True if an event saying {@code next} should replace this status. */
    public boolean canMoveTo(OutcomeStatus next) {
        return next.rank > rank;
    }

    /** True if PayLink considers the biller paid (or possibly paid, for Unknown). */
    public boolean isFailedOrRefunded() {
        return this == FAILED || this == REFUNDED;
    }
}
