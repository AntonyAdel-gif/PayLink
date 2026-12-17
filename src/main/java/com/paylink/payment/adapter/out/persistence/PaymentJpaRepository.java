package com.paylink.payment.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.paylink.payment.domain.PaymentStatus;

/** Spring Data access to {@code payment.payments}. */
interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByReference(String reference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentEntity p where p.reference = :reference")
    Optional<PaymentEntity> findByReferenceForUpdate(@Param("reference") String reference);

    Optional<PaymentEntity> findByPayerUserIdAndIdempotencyKey(UUID payerUserId, String idempotencyKey);

    @Query("select sum(p.amount) from PaymentEntity p where p.payerUserId = :payer and p.createdAt >= :since"
            + " and p.status in :statuses")
    BigDecimal sumAmount(@Param("payer") UUID payer, @Param("since") Instant since,
            @Param("statuses") Collection<PaymentStatus> statuses);

    long countByPayerUserIdAndCreatedAtGreaterThanEqual(UUID payerUserId, Instant since);

    @Query("select p from PaymentEntity p where p.status = :status and p.nextRequeryAt <= :now"
            + " order by p.nextRequeryAt")
    List<PaymentEntity> findDue(@Param("status") PaymentStatus status, @Param("now") Instant now, Pageable page);
}
