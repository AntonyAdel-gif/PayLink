package com.paylink.wallet.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.paylink.wallet.domain.LedgerEntryType;

/** Spring Data access to {@code wallet.ledger_entries}. Only inserts and reads are used. */
interface LedgerEntryJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {

    @Query("select sum(e.amount) from LedgerEntryEntity e where e.walletId = :walletId")
    BigDecimal sumAmountByWalletId(@Param("walletId") UUID walletId);

    boolean existsByPaymentReferenceAndType(String paymentReference, LedgerEntryType type);

    List<LedgerEntryEntity> findByWalletIdOrderByCreatedAtDesc(UUID walletId, Pageable pageable);
}
