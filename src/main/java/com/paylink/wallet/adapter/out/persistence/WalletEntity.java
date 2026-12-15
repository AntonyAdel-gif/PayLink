package com.paylink.wallet.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.domain.WalletOwnerType;

/** Row of {@code wallet.wallets}. It has no balance column: the balance is computed from the ledger (FR-5). */
@Entity
@Table(schema = "wallet", name = "wallets")
class WalletEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 20)
    private WalletOwnerType ownerType;

    @Column(nullable = false, length = 3)
    private String currency;

    protected WalletEntity() {
        // for JPA
    }

    static WalletEntity from(Wallet w) {
        WalletEntity e = new WalletEntity();
        e.id = w.id();
        e.ownerUserId = w.ownerUserId();
        e.ownerType = w.ownerType();
        e.currency = w.currency();
        return e;
    }

    Wallet toDomain() {
        return new Wallet(id, ownerUserId, ownerType, currency);
    }
}
