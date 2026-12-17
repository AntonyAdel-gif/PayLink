package com.paylink.payment.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import org.hibernate.annotations.Nationalized;

import com.paylink.common.domain.Money;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentOrder;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.domain.StatusChange;

/** Row of {@code payment.payments}, with the customer's inputs in {@code payment.payment_fields}. */
@Entity
@Table(schema = "payment", name = "payments")
class PaymentEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 40, unique = true)
    private String reference;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "payer_user_id", nullable = false)
    private UUID payerUserId;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "agent_payment", nullable = false)
    private boolean agentPayment;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "biller_code", nullable = false, length = 40)
    private String billerCode;

    @Nationalized
    @Column(name = "account_ref", nullable = false, length = 100)
    private String accountRef;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "payment", name = "payment_fields", joinColumns = @JoinColumn(name = "payment_id"))
    @MapKeyColumn(name = "field_name", length = 50)
    @Nationalized
    @Column(name = "field_value", nullable = false, length = 200)
    private Map<String, String> fields = new HashMap<>();

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal fee;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Nationalized
    @Column(name = "status_reason", length = 500)
    private String statusReason;

    @Column(name = "hold_id")
    private UUID holdId;

    @Column(name = "biller_reference", length = 100)
    private String billerReference;

    @Column(name = "requery_attempts", nullable = false)
    private int requeryAttempts;

    @Column(name = "unknown_since")
    private Instant unknownSince;

    @Column(name = "next_requery_at")
    private Instant nextRequeryAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PaymentEntity() {
        // for JPA
    }

    static PaymentEntity from(Payment p) {
        PaymentEntity e = new PaymentEntity();
        PaymentOrder o = p.getOrder();
        e.id = p.getId();
        e.reference = o.reference();
        e.idempotencyKey = o.idempotencyKey();
        e.payerUserId = o.payerUserId();
        e.walletId = o.walletId();
        e.agentPayment = o.agentPayment();
        e.serviceId = o.serviceId();
        e.billerCode = o.billerCode();
        e.accountRef = o.accountRef();
        e.fields = new HashMap<>(o.fields());
        e.amount = o.amount().amount();
        e.fee = o.fee().amount();
        e.total = o.total().amount();
        e.createdAt = p.getCreatedAt();
        e.copyState(p);
        return e;
    }

    /** Copies what can change after creation; the order itself never changes. */
    void copyState(Payment p) {
        status = p.getStatus();
        statusReason = p.getStatusReason();
        holdId = p.getHoldId();
        billerReference = p.getBillerReference();
        requeryAttempts = p.getRequeryAttempts();
        unknownSince = p.getUnknownSince();
        nextRequeryAt = p.getNextRequeryAt();
        updatedAt = p.getUpdatedAt();
    }

    Payment toDomain(List<StatusChange> history) {
        PaymentOrder order = new PaymentOrder(reference, idempotencyKey, payerUserId, walletId, agentPayment,
                serviceId, billerCode, accountRef, fields, Money.egp(amount), Money.egp(fee));
        return new Payment(id, order, status, statusReason, holdId, billerReference, requeryAttempts, unknownSince,
                nextRequeryAt, createdAt, updatedAt, history);
    }

    UUID getId() {
        return id;
    }
}
