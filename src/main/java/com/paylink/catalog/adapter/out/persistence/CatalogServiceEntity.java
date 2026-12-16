package com.paylink.catalog.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** A row of catalog.services with its required fields. Amounts are in EGP. */
@Entity
@Table(schema = "catalog", name = "services")
public class CatalogServiceEntity {

    @Id
    private UUID id;

    @Column(name = "biller_id", nullable = false)
    private UUID billerId;

    @Nationalized
    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "min_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal minAmount;

    @Column(name = "max_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal maxAmount;

    @Column(nullable = false)
    private boolean active;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "catalog", name = "required_fields", joinColumns = @JoinColumn(name = "service_id"))
    @OrderColumn(name = "field_order")
    private List<RequiredFieldEmbeddable> requiredFields = new ArrayList<>();

    protected CatalogServiceEntity() {
    }

    CatalogServiceEntity(UUID id, UUID billerId, String name, BigDecimal minAmount, BigDecimal maxAmount,
            boolean active, List<RequiredFieldEmbeddable> requiredFields) {
        this.id = id;
        this.billerId = billerId;
        this.name = name;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.active = active;
        this.requiredFields = new ArrayList<>(requiredFields);
    }

    UUID getId() {
        return id;
    }

    UUID getBillerId() {
        return billerId;
    }

    String getName() {
        return name;
    }

    BigDecimal getMinAmount() {
        return minAmount;
    }

    BigDecimal getMaxAmount() {
        return maxAmount;
    }

    boolean isActive() {
        return active;
    }

    List<RequiredFieldEmbeddable> getRequiredFields() {
        return requiredFields;
    }
}
