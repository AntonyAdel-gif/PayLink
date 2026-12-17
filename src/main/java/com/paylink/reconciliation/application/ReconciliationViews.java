package com.paylink.reconciliation.application;

import com.paylink.reconciliation.domain.ReconciliationDifference;
import com.paylink.reconciliation.domain.ReconciliationReport;
import com.paylink.reconciliation.port.in.dto.ReconciliationDifferenceView;
import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;

/** Turns reports into the records of the public API. */
final class ReconciliationViews {

    private ReconciliationViews() {
    }

    static ReconciliationReportView view(ReconciliationReport report) {
        return new ReconciliationReportView(report.id(), report.billerCode(), report.settlementDate(),
                report.matched(), report.differences().stream().map(ReconciliationViews::view).toList());
    }

    private static ReconciliationDifferenceView view(ReconciliationDifference difference) {
        return new ReconciliationDifferenceView(difference.paymentReference(), difference.type().name(),
                difference.description(), false);
    }
}
