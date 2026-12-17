package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.reconciliation.port.in.GetReconciliationReportUseCase;
import com.paylink.reconciliation.port.in.RunReconciliationUseCase;
import com.paylink.reconciliation.port.in.dto.ReconciliationDifferenceView;
import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 7 (FR-26): the nightly settlement file lists a payment PayLink has as Failed. The difference is flagged
 * in the reconciliation report for support to review, and nothing else changes: the customer keeps the refund.
 *
 * <p>The whole event-driven path is real: payment events go through the outbox and RabbitMQ to Reconciliation's own
 * copy of payment outcomes, and the settlement file is read from the settlement-files folder.
 */
class HardCase7SettlementListsFailedPaymentIT extends HardCaseTestBase {

    @Autowired
    RunReconciliationUseCase reconciliation;

    @Autowired
    GetReconciliationReportUseCase reports;

    @Test
    void aFailedPaymentListedInTheSettlementFileIsFlaggedForSupportAndNotChanged() throws IOException {
        BILLER.answer = BillerResult.refused("E-12", "the meter is blocked");
        AccountView sara = customerWith("1000.00");
        PaymentResult failed = pay(sara, "350.00", "HC7-1");
        assertThat(failed.status()).isEqualTo("REFUNDED");
        LocalDate day = reconciliationKnows(failed.reference(), "REFUNDED");

        // ElectroCo's file says it was paid anyway
        writeElectroCoFile(day, failed.reference() + ",ELC-000777,12345678,350.00," + day + "T10:00:00Z");
        ReconciliationReportView report = reconciliation.run("ELECTROCO", day);

        assertThat(report.differences()).contains(new ReconciliationDifferenceView(failed.reference(),
                "STATUS_MISMATCH", "PayLink has REFUNDED but the biller lists it as paid", false));
        assertThat(reports.findById(report.id())).contains(report);
        assertThat(reports.findBySettlementDate(day)).contains(report);
        // only flagged: the payment and the customer's money are untouched
        assertThat(paymentStatus(failed.reference())).isEqualTo("REFUNDED");
        assertThat(available(sara)).isEqualTo(Money.egp("1000.00"));
        assertThat(held(sara)).isEqualTo(Money.egp("0.00"));
    }

    @Test
    void anUnknownPaymentListedAsPaidIsCompletedThroughTheSettlementMatchedEvent() throws IOException {
        BILLER.answer = BillerResult.timeout();
        AccountView omar = customerWith("1000.00");
        PaymentResult unknown = pay(omar, "350.00", "HC7-2");
        assertThat(unknown.status()).isEqualTo("UNKNOWN");
        LocalDate day = reconciliationKnows(unknown.reference(), "UNKNOWN");

        writeElectroCoFile(day, unknown.reference() + ",ELC-000778,12345678,350.00," + day + "T10:00:00Z");
        ReconciliationReportView report = reconciliation.run("ELECTROCO", day);

        assertThat(report.differences()).extracting(ReconciliationDifferenceView::paymentReference)
                .doesNotContain(unknown.reference());
        // Payment Processing gets settlement.matched from RabbitMQ and completes it: the hold becomes the charge
        eventually(() -> "COMPLETED".equals(paymentStatus(unknown.reference())));
        assertThat(available(omar)).isEqualTo(Money.egp("647.50"));
        assertThat(held(omar)).isEqualTo(Money.egp("0.00"));
        reconciliationKnows(unknown.reference(), "COMPLETED");
    }

    /** Waits until Reconciliation's copy of the payment has {@code status}; returns the day it belongs to. */
    private LocalDate reconciliationKnows(String reference, String status) {
        String sql = "select status from recon.payment_outcomes where payment_reference = ?";
        eventually(() -> status.equals(jdbc.query(sql, rs -> rs.next() ? rs.getString(1) : null, reference)));
        return jdbc.queryForObject("select payment_date from recon.payment_outcomes where payment_reference = ?",
                LocalDate.class, reference);
    }

    private static void writeElectroCoFile(LocalDate day, String... lines) throws IOException {
        String header = "payment_reference,biller_reference,account,amount,paid_at\n";
        Files.writeString(SETTLEMENT_FILES.resolve("electroco-" + day + ".csv"),
                header + String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }
}
