package com.paylink.reconciliation.adapter.out.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.springframework.data.domain.Persistable;

import com.paylink.reconciliation.domain.SettlementFile;

/** Row of {@code recon.settlement_files}, with its lines in {@code recon.settlement_records}. */
@Entity
@Table(schema = "recon", name = "settlement_files")
class SettlementFileEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "biller_code", nullable = false, length = 30)
    private String billerCode;

    @Column(name = "file_date", nullable = false)
    private LocalDate fileDate;

    @Column(name = "file_name", length = 200)
    private String fileName;

    @Column(name = "record_count", nullable = false)
    private int recordCount;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "settlement_file_id", nullable = false)
    private List<SettlementRecordEntity> records = new ArrayList<>();

    @Transient
    private boolean isNew;

    protected SettlementFileEntity() {
        // for JPA
    }

    static SettlementFileEntity fromDomain(SettlementFile file, Instant receivedAt) {
        SettlementFileEntity entity = new SettlementFileEntity();
        entity.id = UUID.randomUUID();
        entity.billerCode = file.billerCode();
        entity.fileDate = file.settlementDate();
        entity.fileName = file.fileName();
        entity.recordCount = file.records().size();
        entity.receivedAt = receivedAt;
        file.records().forEach(r -> entity.records.add(SettlementRecordEntity.fromDomain(r)));
        entity.isNew = true;
        return entity;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
