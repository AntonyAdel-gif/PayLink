package com.paylink.payment.port.in.dto;

/** What an asynchronous biller (TopUpNet) reports in its callback. */
public enum CallbackOutcome {
    SUCCESS,
    FAILED
}
