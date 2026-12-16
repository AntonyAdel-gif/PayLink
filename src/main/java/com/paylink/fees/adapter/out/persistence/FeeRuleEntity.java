package com.paylink.fees.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** A row of fees.fee_rules. Only the columns of {@code feeType} are set. Amounts are in EGP. */
@Entity
@Table(schema = "fees", name = "fee_rules")
public class FeeRuleEntity {

    @Id
    @Column(name = "service_id")
    private UUID serviceId;

    @Column(name = "fee_type", nullable = false, length = 20)
    private String feeType;

    @Column(name = "fixed_amount", precision = 19, scale = 2)
    private BigDecimal fixedAmount;

    @Column(name = "percent_rate", precision = 9, scale = 4)
    private BigDecimal percent;

    @Column(name = "minimum_fee", precision = 19, scale = 2)
    private BigDecimal minimumFee;

    @Column(name = "tier_threshold", precision = 19, scale = 2)
    private BigDecimal tierThreshold;

    @Column(name = "low_fee", precision = 19, scale = 2)
    private BigDecimal lowFee;

    @Column(name = "high_fee", precision = 19, scale = 2)
    private BigDecimal highFee;

    protected FeeRuleEntity() {
    }

    FeeRuleEntity(UUID serviceId, String feeType) {
        this.serviceId = serviceId;
        this.feeType = feeType;
    }

    UUID getServiceId() {
        return serviceId;
    }

    String getFeeType() {
        return feeType;
    }

    BigDecimal getFixedAmount() {
        return fixedAmount;
    }

    void setFixedAmount(BigDecimal fixedAmount) {
        this.fixedAmount = fixedAmount;
    }

    BigDecimal getPercent() {
        return percent;
    }

    void setPercent(BigDecimal percent) {
        this.percent = percent;
    }

    BigDecimal getMinimumFee() {
        return minimumFee;
    }

    void setMinimumFee(BigDecimal minimumFee) {
        this.minimumFee = minimumFee;
    }

    BigDecimal getTierThreshold() {
        return tierThreshold;
    }

    void setTierThreshold(BigDecimal tierThreshold) {
        this.tierThreshold = tierThreshold;
    }

    BigDecimal getLowFee() {
        return lowFee;
    }

    void setLowFee(BigDecimal lowFee) {
        this.lowFee = lowFee;
    }

    BigDecimal getHighFee() {
        return highFee;
    }

    void setHighFee(BigDecimal highFee) {
        this.highFee = highFee;
    }
}
