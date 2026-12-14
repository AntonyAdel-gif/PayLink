package com.paylink.payment.port.in.dto;

import java.time.Instant;

/** One state change of a payment. {@code fromStatus} is null for the first entry. */
public record PaymentHistoryView(String fromStatus, String toStatus, String reason, Instant occurredAt) {
}
