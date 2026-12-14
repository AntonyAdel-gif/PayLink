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

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.Hold;
import com.paylink.wallet.domain.HoldStatus;

/** Row of {@code wallet.holds}. */
@Entity
@Table(schema = "wallet", name = "holds")
class HoldEntity {

    @Id
    private UUID id;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "payment_reference", nullable = false, length = 40, unique = true)
    private String paymentReference;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HoldStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected HoldEntity() {
        // for JPA
    }

    static HoldEntity from(Hold h) {
        HoldEntity e = new HoldEntity();
        e.id = h.getId();
        e.walletId = h.getWalletId();
        e.paymentReference = h.getPaymentReference();
        e.amount = h.getAmount().amount();
        e.status = h.getStatus();
        e.createdAt = h.getCreatedAt();
        e.closedAt = h.getClosedAt();
        return e;
    }

    Hold toDomain() {
        return new Hold(id, walletId, paymentReference, Money.egp(amount), status, createdAt, closedAt);
    }
}
