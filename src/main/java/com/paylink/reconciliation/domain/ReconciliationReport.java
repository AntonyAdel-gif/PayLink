package com.paylink.reconciliation.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A saved reconciliation run: one biller, one settlement day. */
public record ReconciliationReport(
        UUID id,
        String billerCode,
        LocalDate settlementDate,
        Instant runAt,
        int matched,
        List<ReconciliationDifference> differences) {

    public ReconciliationReport {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(settlementDate, "settlementDate");
        Objects.requireNonNull(runAt, "runAt");
        differences = List.copyOf(differences);
    }

    public static ReconciliationReport of(SettlementFile file, ReconciliationResult result, Instant runAt) {
        return new ReconciliationReport(UUID.randomUUID(), file.billerCode(), file.settlementDate(), runAt,
                result.matched(), result.differences());
    }
}
