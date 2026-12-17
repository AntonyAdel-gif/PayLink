package com.paylink.reconciliation.domain;

/** Why a payment is flagged in a reconciliation report for support to review. */
public enum DifferenceType {

    /** The file lists a payment PayLink has no record of. */
    MISSING_IN_PAYLINK,

    /** PayLink has a Completed or Unknown payment of that day that the file does not list. */
    MISSING_IN_FILE,

    /** The file lists as paid a payment PayLink has as Failed or Refunded (hard case 7). */
    STATUS_MISMATCH,

    /** Both sides have the payment, with different amounts. */
    AMOUNT_MISMATCH,

    /** The file lists the same payment more than once. */
    DUPLICATE_IN_FILE
}
