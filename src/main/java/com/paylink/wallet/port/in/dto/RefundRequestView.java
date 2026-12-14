package com.paylink.wallet.port.in.dto;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** FR-27. {@code status} is PENDING, APPROVED or REJECTED; {@code decidedAt} is null while pending. */
public record RefundRequestView(
        UUID id,
        String paymentReference,
        Money amount,
        String status,
        Instant requestedAt,
        Instant decidedAt) {
}
