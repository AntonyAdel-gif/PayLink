package com.paylink.reconciliation.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compares a biller's settlement file with PayLink's payments (FR-26, hard case 7).
 *
 * <p>Rules, for each line of the file:
 * <ul>
 *   <li>PayLink has no such payment: MISSING_IN_PAYLINK.</li>
 *   <li>Different amount: AMOUNT_MISMATCH (even for an Unknown payment, which is then not confirmed).</li>
 *   <li>Completed in PayLink: matched.</li>
 *   <li>Unknown in PayLink: matched, and confirmed (Unknown to Completed).</li>
 *   <li>Failed or Refunded in PayLink: STATUS_MISMATCH. Nothing is changed: the customer was refunded but the
 *       biller says it was paid, so a person must decide.</li>
 *   <li>The same payment twice in the file: DUPLICATE_IN_FILE.</li>
 * </ul>
 * Then every Completed or Unknown payment of that biller and day that the file does not list is MISSING_IN_FILE.
 * An Unknown payment is never failed or refunded here (brief 2.5: only when the system is sure).
 */
public final class Reconciler {

    private Reconciler() {
    }

    /**
     * @param file     the settlement file
     * @param payments PayLink's payments of that biller: those of the file's day, plus any the file names
     */
    public static ReconciliationResult reconcile(SettlementFile file, Collection<PaymentOutcome> payments) {
        Map<String, PaymentOutcome> byReference = new HashMap<>();
        for (PaymentOutcome payment : payments) {
            if (payment.billerCode().equalsIgnoreCase(file.billerCode())) {
                byReference.put(payment.paymentReference(), payment);
            }
        }
        int matched = 0;
        List<ReconciliationDifference> differences = new ArrayList<>();
        List<SettlementRecord> toConfirm = new ArrayList<>();
        Set<String> listed = new HashSet<>();

        for (SettlementRecord line : file.records()) {
            String reference = line.paymentReference();
            if (!listed.add(reference)) {
                differences.add(new ReconciliationDifference(reference, DifferenceType.DUPLICATE_IN_FILE,
                        "Listed again on line " + line.lineNumber()));
                continue;
            }
            PaymentOutcome payment = byReference.get(reference);
            if (payment == null) {
                differences.add(new ReconciliationDifference(reference, DifferenceType.MISSING_IN_PAYLINK,
                        "The biller lists " + line.amount() + " but PayLink has no such payment"));
            } else if (!payment.amount().equals(line.amount())) {
                differences.add(new ReconciliationDifference(reference, DifferenceType.AMOUNT_MISMATCH,
                        "PayLink has " + payment.amount() + " (" + payment.status() + "), the biller lists "
                                + line.amount()));
            } else if (payment.status().isFailedOrRefunded()) {
                differences.add(new ReconciliationDifference(reference, DifferenceType.STATUS_MISMATCH,
                        "PayLink has " + payment.status() + " but the biller lists it as paid"));
            } else {
                matched++;
                if (payment.status() == OutcomeStatus.UNKNOWN) {
                    toConfirm.add(line);
                }
            }
        }

        for (PaymentOutcome payment : byReference.values()) {
            boolean shouldBeListed = payment.paymentDate().equals(file.settlementDate())
                    && !payment.status().isFailedOrRefunded();
            if (shouldBeListed && !listed.contains(payment.paymentReference())) {
                differences.add(new ReconciliationDifference(payment.paymentReference(),
                        DifferenceType.MISSING_IN_FILE, "PayLink has " + payment.amount() + " as "
                                + payment.status() + " but the biller does not list it"));
            }
        }
        differences.sort((a, b) -> a.paymentReference().compareTo(b.paymentReference()));
        return new ReconciliationResult(matched, differences, toConfirm);
    }
}
