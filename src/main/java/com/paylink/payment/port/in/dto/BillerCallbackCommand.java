package com.paylink.payment.port.in.dto;

/**
 * FR-14: a biller callback, already translated from the biller's own format by its adapter.
 * {@code callbackId} identifies the callback so a duplicate is ignored (hard case 6).
 */
public record BillerCallbackCommand(
        String billerCode,
        String callbackId,
        String paymentReference,
        CallbackOutcome outcome,
        String billerReference,
        String errorCode,
        String message) {
}
