package com.paylink.reconciliation.domain;

import java.util.Objects;

import com.paylink.common.domain.Money;

/**
 * One line of a settlement file: a payment the biller says it received.
 *
 * @param lineNumber       line in the file (the header is line 1), shown to support
 * @param paymentReference PayLink's reference, echoed by the biller
 * @param billerReference  the biller's own receipt number (may be empty)
 * @param account          meter, account or phone number (may be empty)
 * @param amount           the amount the biller received
 */
public record SettlementRecord(
        int lineNumber,
        String paymentReference,
        String billerReference,
        String account,
        Money amount) {

    public SettlementRecord {
        Objects.requireNonNull(paymentReference, "paymentReference");
        Objects.requireNonNull(amount, "amount");
    }
}
