package com.paylink.mock.aquaco;

/**
 * AquaCo's own error codes. They differ from ElectroCo's on purpose (brief section 2.4), so PayLink's
 * AquaCo adapter must translate them.
 */
public enum AquaCoErrorCode {
    /** Success. */
    A000("OK"),
    /** The account number does not exist. */
    E101("Account not found"),
    /** The amount is above the outstanding bill: AquaCo refuses overpayments. */
    E102("Amount exceeds outstanding balance"),
    /** The amount is zero, negative or has more than 2 decimals. */
    E103("Invalid amount"),
    /** No payment with this transaction id. */
    E104("Transaction not found"),
    /** A required element is missing or the XML is not understood. */
    E200("Malformed request"),
    /** AquaCo's system is down. */
    E900("System unavailable"),
    /** Payment refused for another reason (used in REFUSE mode when no code is configured). */
    E999("Payment rejected");

    private final String description;

    AquaCoErrorCode(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
