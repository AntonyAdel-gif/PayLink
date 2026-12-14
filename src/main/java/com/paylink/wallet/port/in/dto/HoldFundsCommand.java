package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/** FR-12: move {@code amount} (bill + fee) from available to held for one payment. */
public record HoldFundsCommand(UUID walletId, String paymentReference, Money amount, UUID actorId) {
}
