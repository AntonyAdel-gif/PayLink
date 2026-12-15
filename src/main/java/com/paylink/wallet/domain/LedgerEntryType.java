package com.paylink.wallet.domain;

/**
 * Kinds of ledger entry and the sign each one must have. A credit adds to the available balance, a debit takes
 * from it.
 */
public enum LedgerEntryType {
    /** Money added by a simulated card or agent cash (FR-4). */
    TOPUP(true),
    /** Money moved from available to held for one payment (FR-12). */
    HOLD(false),
    /** A failed payment returns its held money (FR-12). */
    HOLD_RELEASE(true),
    /** PayLink's service fee, credited to the SYSTEM wallet when a payment completes. */
    FEE_INCOME(true),
    /** The agent's share of the fee, credited to the agent's wallet (FR-17). */
    COMMISSION(true),
    /** The same commission, debited from the SYSTEM wallet (FR-17). */
    COMMISSION_PAID(false),
    /** Compensating credit for an approved refund of a completed payment (FR-27). */
    REFUND(true);

    private final boolean credit;

    LedgerEntryType(boolean credit) {
        this.credit = credit;
    }

    public boolean isCredit() {
        return credit;
    }
}
