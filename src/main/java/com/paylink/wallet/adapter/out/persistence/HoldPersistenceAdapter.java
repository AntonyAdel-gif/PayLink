package com.paylink.wallet.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.Hold;
import com.paylink.wallet.domain.HoldStatus;
import com.paylink.wallet.port.out.HoldRepository;

/** Implements {@link HoldRepository} with Spring Data JPA on the {@code wallet} schema only (ADR-0003). */
@Component
class HoldPersistenceAdapter implements HoldRepository {

    private final HoldJpaRepository jpa;

    HoldPersistenceAdapter(HoldJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Hold> findById(UUID id) {
        return jpa.findById(id).map(HoldEntity::toDomain);
    }

    @Override
    public Optional<Hold> findByIdForUpdate(UUID id) {
        return jpa.findByIdForUpdate(id).map(HoldEntity::toDomain);
    }

    @Override
    public Optional<Hold> findByPaymentReference(String paymentReference) {
        return jpa.findByPaymentReference(paymentReference).map(HoldEntity::toDomain);
    }

    @Override
    public Money sumActiveByWallet(UUID walletId) {
        BigDecimal sum = jpa.sumAmountByWalletIdAndStatus(walletId, HoldStatus.ACTIVE);
        return sum == null ? Money.ZERO : Money.egp(sum);
    }

    @Override
    public void save(Hold hold) {
        jpa.save(HoldEntity.from(hold));
    }
}
