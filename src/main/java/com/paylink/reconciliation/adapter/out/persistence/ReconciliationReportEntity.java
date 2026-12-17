package com.paylink.reconciliation.adapter.out.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.springframework.data.domain.Persistable;

import com.paylink.reconciliation.domain.ReconciliationDifference;
import com.paylink.reconciliation.domain.ReconciliationReport;

/** Row of {@code recon.reconciliation_reports}, with its differences. */
@Entity
@Table(schema = "recon", name = "reconciliation_reports")
class ReconciliationReportEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "settlement_file_id", nullable = false)
    private UUID settlementFileId;

    @Column(name = "biller_code", nullable = false, length = 30)
    private String billerCode;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @Column(name = "run_at", nullable = false)
    private Instant runAt;

    @Column(name = "total_matched", nullable = false)
    private int totalMatched;

    @Column(name = "total_differences", nullable = false)
    private int totalDifferences;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "report_id", nullable = false)
    @OrderBy("position")
    private List<ReconciliationDifferenceEntity> differences = new ArrayList<>();

    @Transient
    private boolean isNew;

    protected ReconciliationReportEntity() {
        // for JPA
    }

    static ReconciliationReportEntity fromDomain(ReconciliationReport report, UUID settlementFileId) {
        ReconciliationReportEntity entity = new ReconciliationReportEntity();
        entity.id = report.id();
        entity.settlementFileId = settlementFileId;
        entity.billerCode = report.billerCode();
        entity.settlementDate = report.settlementDate();
        entity.runAt = report.runAt();
        entity.totalMatched = report.matched();
        entity.totalDifferences = report.differences().size();
        List<ReconciliationDifference> differences = report.differences();
        for (int i = 0; i < differences.size(); i++) {
            entity.differences.add(ReconciliationDifferenceEntity.fromDomain(differences.get(i), i));
        }
        entity.isNew = true;
        return entity;
    }

    ReconciliationReport toDomain() {
        return new ReconciliationReport(id, billerCode, settlementDate, runAt, totalMatched,
                differences.stream().map(ReconciliationDifferenceEntity::toDomain).toList());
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
