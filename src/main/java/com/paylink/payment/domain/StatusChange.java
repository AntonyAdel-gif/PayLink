package com.paylink.payment.domain;

import java.time.Instant;
import java.util.Objects;

/** One state change of a payment, kept forever (FR-20). {@code from} is null for the first entry. */
public record StatusChange(PaymentStatus from, PaymentStatus to, String reason, Instant occurredAt) {

    public StatusChange {
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
