package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/** FR-3: balances computed from the ledger. total = available + held. */
public record BalanceView(UUID walletId, Money available, Money held, Money total) {
}
