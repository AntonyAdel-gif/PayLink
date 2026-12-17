package com.paylink.payment.adapter.out.events;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

/** Spring Data access to {@code payment.outbox_events}. */
interface OutboxJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {

    /**
     * Unsent events, oldest first, locked for this relay run. Rows another relay instance has locked are skipped
     * (lock timeout -2 = SKIP LOCKED, READPAST on SQL Server), so two instances never send the same row together.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select e from OutboxEventEntity e where e.sentAt is null order by e.createdAt")
    List<OutboxEventEntity> lockUnsent(Limit limit);

    long countBySentAtIsNull();
}
