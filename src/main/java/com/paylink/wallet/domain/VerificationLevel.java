package com.paylink.wallet.domain;

/** FR-1, FR-2: a customer starts BASIC; an admin can upgrade them to VERIFIED (higher daily limit). */
public enum VerificationLevel {
    BASIC,
    VERIFIED
}
