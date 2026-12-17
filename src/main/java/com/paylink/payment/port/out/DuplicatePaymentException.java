package com.paylink.payment.port.out;

/**
 * Another request with the same payer and idempotency key saved its payment first (two identical requests
 * at the same moment, hard case 1). The caller returns that payment's result instead.
 */
public class DuplicatePaymentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicatePaymentException(String idempotencyKey, Throwable cause) {
        super("idempotency key already used: " + idempotencyKey, cause);
    }
}
