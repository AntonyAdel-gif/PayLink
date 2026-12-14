package com.paylink.payment.port.out.biller;

/** What a biller answered. */
public enum BillerOutcome {
    /** Paid immediately (ElectroCo, AquaCo). */
    PAID,
    /** Refused, with an error code (e.g. AquaCo rejects amounts above the bill). */
    REFUSED,
    /** Accepted for later processing; the final answer comes by callback (TopUpNet) or result file (NetCo). */
    ACCEPTED,
    /** No answer within the timeout: the payment becomes Unknown. */
    TIMEOUT
}
