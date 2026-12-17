package com.paylink.reconciliation.domain;

import java.util.List;

/**
 * The outcome of comparing one settlement file with PayLink's payments.
 *
 * @param matched     file lines that agree with PayLink (including Unknown payments the file confirms)
 * @param differences everything support must review
 * @param toConfirm   Unknown payments the file lists as paid with the right amount: the only automatic change
 *                    (Unknown to Completed, done by Payment Processing)
 */
public record ReconciliationResult(
        int matched,
        List<ReconciliationDifference> differences,
        List<SettlementRecord> toConfirm) {

    public ReconciliationResult {
        differences = List.copyOf(differences);
        toConfirm = List.copyOf(toConfirm);
    }
}
