package com.paylink.wallet.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.paylink.wallet.domain.WalletOwnerType;

/** Spring Data access to {@code wallet.wallets}. */
interface WalletJpaRepository extends JpaRepository<WalletEntity, UUID> {

    /** On SQL Server this reads the row WITH (UPDLOCK, HOLDLOCK, ROWLOCK) until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WalletEntity w where w.id = :id")
    Optional<WalletEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<WalletEntity> findByOwnerUserId(UUID ownerUserId);

    Optional<WalletEntity> findFirstByOwnerType(WalletOwnerType ownerType);
}
