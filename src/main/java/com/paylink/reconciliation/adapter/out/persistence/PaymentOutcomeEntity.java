package com.paylink.reconciliation.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.springframework.data.domain.Persistable;

import com.paylink.common.domain.Money;
import com.paylink.reconciliation.domain.OutcomeStatus;
import com.paylink.reconciliation.domain.PaymentOutcome;

/** Row of {@code recon.payment_outcomes}. */
@Entity
@Table(schema = "recon", name = "payment_outcomes")
class PaymentOutcomeEntity implements Persistable<String> {

    @Id
    @Column(name = "payment_reference", length = 40)
    private String paymentReference;

    @Column(name = "biller_code", nullable = false, length = 30)
    private String billerCode;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutcomeStatus status;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Transient
    private boolean isNew;

    protected PaymentOutcomeEntity() {
        // for JPA
    }

    static PaymentOutcomeEntity fromDomain(PaymentOutcome outcome, Instant updatedAt, boolean isNew) {
        PaymentOutcomeEntity entity = new PaymentOutcomeEntity();
        entity.paymentReference = outcome.paymentReference();
        entity.billerCode = outcome.billerCode();
        entity.amount = outcome.amount().amount();
        entity.currency = outcome.amount().currency();
        entity.status = outcome.status();
        entity.paymentDate = outcome.paymentDate();
        entity.updatedAt = updatedAt;
        entity.isNew = isNew;
        return entity;
    }

    PaymentOutcome toDomain() {
        return new PaymentOutcome(paymentReference, billerCode, new Money(amount, currency), status, paymentDate);
    }

    @Override
    public String getId() {
        return paymentReference;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
