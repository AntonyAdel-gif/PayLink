package com.paylink.reconciliation.port.out;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.paylink.reconciliation.domain.PaymentOutcome;

/** Reconciliation's own copy of payment outcomes (recon.payment_outcomes, ADR-0003). */
public interface PaymentOutcomeRepository {

    Optional<PaymentOutcome> findByReference(String paymentReference);

    void save(PaymentOutcome outcome);

    /** The payments of one biller that reached their first outcome on {@code date}. */
    List<PaymentOutcome> findByBillerAndDate(String billerCode, LocalDate date);

    List<PaymentOutcome> findByReferences(Collection<String> paymentReferences);
}
