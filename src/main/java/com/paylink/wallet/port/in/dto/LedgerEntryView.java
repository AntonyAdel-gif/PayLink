package com.paylink.wallet.port.in.dto;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** One line of the wallet's transaction history (FR-3, FR-5). {@code amount} is signed. */
public record LedgerEntryView(
        UUID id,
        String type,
        Money amount,
        String paymentReference,
        String reason,
        Instant createdAt) {
}
