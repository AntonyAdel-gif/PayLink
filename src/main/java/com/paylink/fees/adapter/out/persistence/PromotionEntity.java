package com.paylink.fees.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/** A row of fees.promotions. */
@Entity
@Table(schema = "fees", name = "promotions")
public class PromotionEntity {

    @Id
    private UUID id;

    @Column(name = "biller_id", nullable = false)
    private UUID billerId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    protected PromotionEntity() {
    }

    PromotionEntity(UUID id, UUID billerId, LocalDate startDate, LocalDate endDate) {
        this.id = id;
        this.billerId = billerId;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    UUID getId() {
        return id;
    }

    UUID getBillerId() {
        return billerId;
    }

    LocalDate getStartDate() {
        return startDate;
    }

    LocalDate getEndDate() {
        return endDate;
    }
}
