package com.paylink.reconciliation.adapter.out.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.paylink.reconciliation.domain.DifferenceType;
import com.paylink.reconciliation.domain.ReconciliationDifference;

/** Row of {@code recon.reconciliation_differences}: one difference for support to review. */
@Entity
@Table(schema = "recon", name = "reconciliation_differences")
class ReconciliationDifferenceEntity {

    @Id
    private UUID id;

    @Column(name = "position_no", nullable = false)
    private int position;

    @Column(name = "payment_reference", nullable = false, length = 40)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "difference_type", nullable = false, length = 30)
    private DifferenceType differenceType;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false)
    private boolean reviewed;

    protected ReconciliationDifferenceEntity() {
        // for JPA
    }

    static ReconciliationDifferenceEntity fromDomain(ReconciliationDifference difference, int position) {
        ReconciliationDifferenceEntity entity = new ReconciliationDifferenceEntity();
        entity.id = UUID.randomUUID();
        entity.position = position;
        entity.paymentReference = difference.paymentReference();
        entity.differenceType = difference.type();
        entity.description = difference.description();
        entity.reviewed = false;
        return entity;
    }

    ReconciliationDifference toDomain() {
        return new ReconciliationDifference(paymentReference, differenceType, description);
    }
}
