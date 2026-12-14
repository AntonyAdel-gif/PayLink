package com.paylink.reconciliation.port.in;

import java.time.LocalDate;

import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;

/**
 * FR-26: compare a biller's settlement file with PayLink's records and report every difference.
 * Differences are only flagged, except an Unknown payment listed as paid (SettlementMatchedEvent).
 */
public interface RunReconciliationUseCase {

    ReconciliationReportView run(String billerCode, LocalDate settlementDate);
}
