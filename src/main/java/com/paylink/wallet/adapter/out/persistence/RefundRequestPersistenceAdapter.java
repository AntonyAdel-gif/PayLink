package com.paylink.wallet.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.wallet.domain.RefundRequest;
import com.paylink.wallet.port.out.RefundRequestRepository;

/** Implements {@link RefundRequestRepository} with Spring Data JPA on the {@code wallet} schema only (ADR-0003). */
@Component
class RefundRequestPersistenceAdapter implements RefundRequestRepository {

    private final RefundRequestJpaRepository jpa;

    RefundRequestPersistenceAdapter(RefundRequestJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<RefundRequest> findById(UUID id) {
        return jpa.findById(id).map(RefundRequestEntity::toDomain);
    }

    @Override
    public boolean existsByPaymentReference(String paymentReference) {
        return jpa.existsByPaymentReference(paymentReference);
    }

    @Override
    public void save(RefundRequest request) {
        jpa.save(RefundRequestEntity.from(request));
    }
}
