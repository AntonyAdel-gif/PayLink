package com.paylink.wallet.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;
import com.paylink.wallet.port.out.LedgerRepository;

/** Implements {@link LedgerRepository} with Spring Data JPA on the {@code wallet} schema only (ADR-0003). */
@Component
class LedgerPersistenceAdapter implements LedgerRepository {

    private final LedgerEntryJpaRepository jpa;

    LedgerPersistenceAdapter(LedgerEntryJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void append(LedgerEntry entry) {
        jpa.save(LedgerEntryEntity.from(entry));
    }

    @Override
    public Money sumByWallet(UUID walletId) {
        BigDecimal sum = jpa.sumAmountByWalletId(walletId);
        return sum == null ? Money.ZERO : Money.egp(sum);
    }

    @Override
    public boolean existsByPaymentReferenceAndType(String paymentReference, LedgerEntryType type) {
        return jpa.existsByPaymentReferenceAndType(paymentReference, type);
    }

    @Override
    public List<LedgerEntry> findByWallet(UUID walletId, int page, int size) {
        return jpa.findByWalletIdOrderByCreatedAtDesc(walletId, PageRequest.of(page, size)).stream()
                .map(LedgerEntryEntity::toDomain)
                .toList();
    }
}
