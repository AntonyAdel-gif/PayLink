package com.paylink.payment.port.in.dto;

/** What happened to a biller callback. */
public enum CallbackResult {
    PROCESSED,
    DUPLICATE_IGNORED,
    UNKNOWN_PAYMENT
}
