package com.paylink.reconciliation.port.in.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** FR-26: the result of comparing one biller's settlement file with PayLink's records. */
public record ReconciliationReportView(
        UUID id,
        String billerCode,
        LocalDate settlementDate,
        int matched,
        List<ReconciliationDifferenceView> differences) {

    public ReconciliationReportView {
        differences = List.copyOf(differences);
    }
}
