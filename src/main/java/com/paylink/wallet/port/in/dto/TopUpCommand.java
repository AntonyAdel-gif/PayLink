package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * FR-4. {@code actorId} is the customer, or the agent for AGENT_CASH (written to the audit log).
 * {@code cardNumber} is needed for CARD and ignored for AGENT_CASH; it is passed to the simulated card gateway
 * and never stored.
 */
public record TopUpCommand(UUID walletId, Money amount, TopUpSource source, UUID actorId, String cardNumber) {

    @Override
    public String toString() {
        return "TopUpCommand[walletId=" + walletId + ", amount=" + amount + ", source=" + source
                + ", actorId=" + actorId + "]";
    }
}
