package com.paylink.wallet.domain;

import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * A wallet. It stores no balance: the balance is computed from its ledger entries (FR-5).
 * {@code ownerUserId} is null only for the SYSTEM fee-income wallet.
 */
public record Wallet(UUID id, UUID ownerUserId, WalletOwnerType ownerType, String currency) {

    public Wallet {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerType, "ownerType");
        Objects.requireNonNull(currency, "currency");
        if (ownerType != WalletOwnerType.SYSTEM && ownerUserId == null) {
            throw new IllegalArgumentException("A customer or agent wallet needs an owner");
        }
    }

    /** A new, empty EGP wallet for a customer or an agent. */
    public static Wallet openFor(UserAccount owner) {
        WalletOwnerType type = switch (owner.getRole()) {
            case CUSTOMER -> WalletOwnerType.CUSTOMER;
            case AGENT -> WalletOwnerType.AGENT;
            default -> throw new IllegalArgumentException("Only customers and agents have a wallet");
        };
        return new Wallet(UUID.randomUUID(), owner.getId(), type, Money.EGP);
    }

    public boolean isSystem() {
        return ownerType == WalletOwnerType.SYSTEM;
    }
}
