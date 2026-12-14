package com.paylink.wallet.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.domain.WalletOwnerType;
import com.paylink.wallet.port.out.WalletRepository;

/** Implements {@link WalletRepository} with Spring Data JPA on the {@code wallet} schema only (ADR-0003). */
@Component
class WalletPersistenceAdapter implements WalletRepository {

    private final WalletJpaRepository jpa;

    WalletPersistenceAdapter(WalletJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Wallet> findById(UUID id) {
        return jpa.findById(id).map(WalletEntity::toDomain);
    }

    @Override
    public Optional<Wallet> findByIdForUpdate(UUID id) {
        return jpa.findByIdForUpdate(id).map(WalletEntity::toDomain);
    }

    @Override
    public Optional<Wallet> findByOwner(UUID ownerUserId) {
        return jpa.findByOwnerUserId(ownerUserId).map(WalletEntity::toDomain);
    }

    @Override
    public Wallet getSystemWallet() {
        return jpa.findFirstByOwnerType(WalletOwnerType.SYSTEM)
                .map(WalletEntity::toDomain)
                .orElseThrow(() -> new IllegalStateException("The SYSTEM fee-income wallet is missing (see V3)"));
    }

    @Override
    public void save(Wallet wallet) {
        jpa.save(WalletEntity.from(wallet));
    }
}
