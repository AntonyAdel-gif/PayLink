package com.paylink.reconciliation.domain;

import java.time.LocalDate;
import java.util.Objects;

import com.paylink.common.domain.Money;

/**
 * Reconciliation's copy of one payment: enough to compare it with a settlement file.
 *
 * @param paymentReference PayLink's reference, also written in the biller's settlement file
 * @param billerCode       e.g. ELECTROCO
 * @param amount           the bill amount, without PayLink's fee (what the biller receives)
 * @param status           the latest outcome PayLink reached
 * @param paymentDate      the local day the payment reached its first outcome; the settlement file of that day
 *                         should list it
 */
public record PaymentOutcome(
        String paymentReference,
        String billerCode,
        Money amount,
        OutcomeStatus status,
        LocalDate paymentDate) {

    public PaymentOutcome {
        Objects.requireNonNull(paymentReference, "paymentReference");
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(paymentDate, "paymentDate");
    }

    /** This outcome after an event saying {@code next}; unchanged if {@code next} would move it backwards. */
    public PaymentOutcome advanceTo(OutcomeStatus next) {
        return status.canMoveTo(next) ? new PaymentOutcome(paymentReference, billerCode, amount, next, paymentDate)
                : this;
    }
}
