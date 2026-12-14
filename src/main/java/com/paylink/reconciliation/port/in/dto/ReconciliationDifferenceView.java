package com.paylink.reconciliation.port.in.dto;

/**
 * One difference between PayLink and a settlement file. {@code differenceType} is e.g. MISSING_IN_PAYLINK,
 * MISSING_IN_FILE, STATUS_MISMATCH or AMOUNT_MISMATCH.
 */
public record ReconciliationDifferenceView(
        String paymentReference,
        String differenceType,
        String description,
        boolean reviewed) {
}
