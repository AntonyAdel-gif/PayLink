package com.paylink.payment.port.out.biller;

import java.util.Objects;

/** A biller's answer to a payment or status query, already translated by the adapter. */
public record BillerResult(BillerOutcome outcome, String billerReference, String errorCode, String message) {

    public BillerResult {
        Objects.requireNonNull(outcome, "outcome");
    }

    public static BillerResult paid(String billerReference) {
        return new BillerResult(BillerOutcome.PAID, billerReference, null, null);
    }

    public static BillerResult refused(String errorCode, String message) {
        return new BillerResult(BillerOutcome.REFUSED, null, errorCode, message);
    }

    public static BillerResult accepted(String billerReference) {
        return new BillerResult(BillerOutcome.ACCEPTED, billerReference, null, null);
    }

    public static BillerResult timeout() {
        return new BillerResult(BillerOutcome.TIMEOUT, null, null, "No answer from the biller in time");
    }
}
