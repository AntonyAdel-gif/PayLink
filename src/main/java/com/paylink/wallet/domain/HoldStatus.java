package com.paylink.wallet.domain;

/** A hold starts ACTIVE and ends CAPTURED (biller confirmed) or RELEASED (payment failed). */
public enum HoldStatus {
    ACTIVE,
    CAPTURED,
    RELEASED
}
