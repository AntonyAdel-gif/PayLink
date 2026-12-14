package com.paylink.wallet.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.paylink.wallet.domain.HoldStatus;

/** Spring Data access to {@code wallet.holds}. */
interface HoldJpaRepository extends JpaRepository<HoldEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HoldEntity h where h.id = :id")
    Optional<HoldEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<HoldEntity> findByPaymentReference(String paymentReference);

    @Query("select sum(h.amount) from HoldEntity h where h.walletId = :walletId and h.status = :status")
    BigDecimal sumAmountByWalletIdAndStatus(@Param("walletId") UUID walletId, @Param("status") HoldStatus status);
}
