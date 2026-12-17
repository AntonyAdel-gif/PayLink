package com.paylink.reconciliation.port.in;

import java.time.LocalDate;
import java.util.List;

import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;

/** The nightly job: reconcile every configured biller whose settlement file has arrived. */
public interface RunNightlyReconciliationUseCase {

    /** @return one report per biller that delivered a file for {@code settlementDate} */
    List<ReconciliationReportView> runAll(LocalDate settlementDate);
}
