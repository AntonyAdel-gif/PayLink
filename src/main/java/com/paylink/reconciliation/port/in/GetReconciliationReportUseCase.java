package com.paylink.reconciliation.port.in;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;

/** Support reads reconciliation reports (hard case 7). */
public interface GetReconciliationReportUseCase {

    Optional<ReconciliationReportView> findById(UUID reportId);

    List<ReconciliationReportView> findBySettlementDate(LocalDate settlementDate);
}
