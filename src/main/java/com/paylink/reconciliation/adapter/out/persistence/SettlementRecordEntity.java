package com.paylink.reconciliation.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.paylink.reconciliation.domain.SettlementRecord;

/** Row of {@code recon.settlement_records}: one line of a settlement file. */
@Entity
@Table(schema = "recon", name = "settlement_records")
class SettlementRecordEntity {

    @Id
    private UUID id;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(name = "payment_reference", nullable = false, length = 40)
    private String paymentReference;

    @Column(name = "biller_reference", length = 60)
    private String billerReference;

    @Column(length = 40)
    private String account;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    protected SettlementRecordEntity() {
        // for JPA
    }

    static SettlementRecordEntity fromDomain(SettlementRecord record) {
        SettlementRecordEntity entity = new SettlementRecordEntity();
        entity.id = UUID.randomUUID();
        entity.lineNumber = record.lineNumber();
        entity.paymentReference = record.paymentReference();
        entity.billerReference = record.billerReference();
        entity.account = record.account();
        entity.amount = record.amount().amount();
        return entity;
    }
}
