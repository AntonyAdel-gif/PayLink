package com.paylink.common.domain;

/**
 * A business rule was broken (for example an illegal payment transition or a disabled biller).
 *
 * <p>The {@code code} is a stable, machine-readable value (for example {@code PAYMENT_ILLEGAL_TRANSITION})
 * returned to API clients; the message is a clear reason for people (FR-18).
 * Mapped to HTTP 422 by {@link com.paylink.common.web.GlobalExceptionHandler}.
 */
public class DomainException extends RuntimeException {

    private final String code;

    public DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
