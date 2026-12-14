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

import org.hibernate.annotations.Nationalized;

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.RefundRequest;
import com.paylink.wallet.domain.RefundRequestStatus;

/** Row of {@code wallet.refund_requests}. */
@Entity
@Table(schema = "wallet", name = "refund_requests")
class RefundRequestEntity {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "payment_reference", nullable = false, length = 40, unique = true)
    private String paymentReference;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Nationalized
    @Column(length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RefundRequestStatus status;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Nationalized
    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    protected RefundRequestEntity() {
        // for JPA
    }

    static RefundRequestEntity from(RefundRequest r) {
        RefundRequestEntity e = new RefundRequestEntity();
        e.id = r.getId();
        e.customerId = r.getCustomerId();
        e.walletId = r.getWalletId();
        e.paymentReference = r.getPaymentReference();
        e.amount = r.getAmount().amount();
        e.reason = r.getReason();
        e.status = r.getStatus();
        e.requestedAt = r.getRequestedAt();
        e.decidedAt = r.getDecidedAt();
        e.decidedBy = r.getDecidedBy();
        e.decisionReason = r.getDecisionReason();
        return e;
    }

    RefundRequest toDomain() {
        return new RefundRequest(id, customerId, walletId, paymentReference, Money.egp(amount), reason, status,
                requestedAt, decidedAt, decidedBy, decisionReason);
    }
}
