package com.paylink.reconciliation.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.paylink.reconciliation.domain.ReconciliationReport;
import com.paylink.reconciliation.domain.SettlementFile;

/** Saved reports, with the settlement file they were made from. */
public interface ReconciliationReportRepository {

    void save(ReconciliationReport report, SettlementFile file);

    Optional<ReconciliationReport> findById(UUID reportId);

    /** Newest run first. */
    List<ReconciliationReport> findBySettlementDate(LocalDate settlementDate);
}
