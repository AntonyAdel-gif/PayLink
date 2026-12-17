package com.paylink.payment.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Nationalized;
import org.springframework.data.domain.Persistable;

import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.domain.StatusChange;

/** Row of {@code payment.payment_status_history}. Only ever inserted (FR-20). */
@Entity
@Immutable
@Table(schema = "payment", name = "payment_status_history")
class PaymentHistoryEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(name = "seq", nullable = false)
    private int seq;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private PaymentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20)
    private PaymentStatus toStatus;

    @Nationalized
    @Column(length = 500)
    private String reason;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected PaymentHistoryEntity() {
        // for JPA
    }

    static PaymentHistoryEntity of(UUID paymentId, int seq, StatusChange change) {
        PaymentHistoryEntity e = new PaymentHistoryEntity();
        e.id = UUID.randomUUID();
        e.paymentId = paymentId;
        e.seq = seq;
        e.fromStatus = change.from();
        e.toStatus = change.to();
        e.reason = change.reason();
        e.occurredAt = change.occurredAt();
        return e;
    }

    StatusChange toDomain() {
        return new StatusChange(fromStatus, toStatus, reason, occurredAt);
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** Rows are never updated, so every save is an insert (no select first). */
    @Override
    @Transient
    public boolean isNew() {
        return true;
    }
}
