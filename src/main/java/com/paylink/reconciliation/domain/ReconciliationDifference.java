package com.paylink.reconciliation.domain;

import java.util.Objects;

/** One flagged difference. Reconciliation never changes money or payments because of it; support decides. */
public record ReconciliationDifference(
        String paymentReference,
        DifferenceType type,
        String description) {

    public ReconciliationDifference {
        Objects.requireNonNull(paymentReference, "paymentReference");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(description, "description");
    }
}
