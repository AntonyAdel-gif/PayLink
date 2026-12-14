package com.paylink.wallet.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Nationalized;
import org.springframework.data.domain.Persistable;

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;

/**
 * Row of {@code wallet.ledger_entries}. {@link Immutable} and always new: entries are only inserted, never
 * updated or deleted (FR-5).
 */
@Entity
@Immutable
@Table(schema = "wallet", name = "ledger_entries")
class LedgerEntryEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LedgerEntryType type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "hold_id")
    private UUID holdId;

    @Column(name = "payment_reference", length = 40)
    private String paymentReference;

    @Column(length = 20)
    private String source;

    @Nationalized
    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntryEntity() {
        // for JPA
    }

    static LedgerEntryEntity from(LedgerEntry l) {
        LedgerEntryEntity e = new LedgerEntryEntity();
        e.id = l.id();
        e.walletId = l.walletId();
        e.type = l.type();
        e.amount = l.amount().amount();
        e.holdId = l.holdId();
        e.paymentReference = l.paymentReference();
        e.source = l.source();
        e.reason = l.reason();
        e.createdBy = l.createdBy();
        e.createdAt = l.createdAt();
        return e;
    }

    LedgerEntry toDomain() {
        return new LedgerEntry(id, walletId, type, Money.egp(amount), holdId, paymentReference, source, reason,
                createdBy, createdAt);
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
