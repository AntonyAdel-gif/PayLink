package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/** FR-17: move the agent commission from the fee-income wallet to the agent's wallet. */
public record PayCommissionCommand(UUID agentWalletId, String paymentReference, Money commission, UUID actorId) {
}
