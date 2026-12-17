package com.paylink.reconciliation.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** A biller's daily list of the payments it received (brief step 9). */
public record SettlementFile(
        String billerCode,
        LocalDate settlementDate,
        String fileName,
        List<SettlementRecord> records) {

    public SettlementFile {
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(settlementDate, "settlementDate");
        records = List.copyOf(records);
    }
}
