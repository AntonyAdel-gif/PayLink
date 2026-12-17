package com.paylink.reconciliation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.reconciliation.domain.OutcomeStatus;
import com.paylink.reconciliation.domain.PaymentOutcome;
import com.paylink.reconciliation.domain.SettlementFile;
import com.paylink.reconciliation.domain.SettlementRecord;
import com.paylink.reconciliation.port.in.dto.ReconciliationDifferenceView;
import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;
import com.paylink.reconciliation.port.out.ReconciliationSettings;

class ReconciliationServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);
    private static final Instant NOW = Instant.parse("2026-12-16T00:30:00Z");

    private final InMemoryReconciliationStore store = new InMemoryReconciliationStore();
    private final ReconciliationService service = new ReconciliationService(store, store, store, store,
            settings("ELECTROCO", "AQUACO", "TOPUPNET"), new DirectTransactions(), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void hardCase7TheReportFlagsAFailedPaymentTheFileListsAsPaid() {
        store.save(outcome("PL-1", OutcomeStatus.REFUNDED));
        store.addFile(file("ELECTROCO", line("PL-1")));

        ReconciliationReportView report = service.run("electroco", DAY);

        assertThat(report.billerCode()).isEqualTo("ELECTROCO");
        assertThat(report.matched()).isZero();
        assertThat(report.differences()).containsExactly(new ReconciliationDifferenceView("PL-1", "STATUS_MISMATCH",
                "PayLink has REFUNDED but the biller lists it as paid", false));
        assertThat(store.published).isEmpty();
        assertThat(service.findById(report.id())).contains(report);
        assertThat(service.findBySettlementDate(DAY)).containsExactly(report);
    }

    @Test
    void anUnknownPaymentTheFileListsAsPaidIsSentToPaymentForCompletion() {
        store.save(outcome("PL-1", OutcomeStatus.UNKNOWN));
        store.addFile(file("ELECTROCO", line("PL-1")));

        ReconciliationReportView report = service.run("ELECTROCO", DAY);

        assertThat(report.matched()).isEqualTo(1);
        assertThat(store.published).singleElement().satisfies(event -> {
            assertThat(event.paymentReference()).isEqualTo("PL-1");
            assertThat(event.billerCode()).isEqualTo("ELECTROCO");
            assertThat(event.billerReference()).isEqualTo("ELC-1");
            assertThat(event.settlementDate()).isEqualTo(DAY);
            assertThat(event.occurredAt()).isEqualTo(NOW);
            assertThat(event.schemaVersion()).isEqualTo(SettlementMatchedEvent.SCHEMA_VERSION);
        });
    }

    @Test
    void aMissingFileIsNotFound() {
        assertThatThrownBy(() -> service.run("ELECTROCO", DAY)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void theBillerAndDateAreRequired() {
        assertThatThrownBy(() -> service.run(" ", DAY)).isInstanceOf(DomainException.class)
                .hasMessage("The biller code is required");
        assertThatThrownBy(() -> service.run("ELECTROCO", null)).isInstanceOf(DomainException.class)
                .hasMessage("The settlement date is required");
    }

    @Test
    void theNightlyRunReconcilesEveryBillerThatSentAFileAndSkipsTheOthers() {
        store.save(outcome("PL-1", OutcomeStatus.COMPLETED));
        store.addFile(file("ELECTROCO", line("PL-1")));
        store.addFile(file("TOPUPNET"));

        List<ReconciliationReportView> reports = service.runAll(DAY);

        assertThat(reports).extracting(ReconciliationReportView::billerCode).containsExactly("ELECTROCO", "TOPUPNET");
        assertThat(reports.getFirst().matched()).isEqualTo(1);
    }

    @Test
    void aBadFileFromOneBillerDoesNotStopTheOthers() {
        ReconciliationService withBadAquaCo = new ReconciliationService(new BrokenAquaCoFiles(store), store, store,
                store, settings("AQUACO", "ELECTROCO"), new DirectTransactions(), Clock.fixed(NOW, ZoneOffset.UTC));
        store.addFile(file("ELECTROCO"));

        List<ReconciliationReportView> reports = withBadAquaCo.runAll(DAY);

        assertThat(reports).extracting(ReconciliationReportView::billerCode).containsExactly("ELECTROCO");
    }

    private static PaymentOutcome outcome(String reference, OutcomeStatus status) {
        return new PaymentOutcome(reference, "ELECTROCO", Money.egp("350.00"), status, DAY);
    }

    private static SettlementFile file(String biller, SettlementRecord... records) {
        return new SettlementFile(biller, DAY, biller.toLowerCase() + "-" + DAY + ".csv", List.of(records));
    }

    private static SettlementRecord line(String reference) {
        return new SettlementRecord(2, reference, "ELC-1", "12345678", Money.egp("350.00"));
    }

    private static ReconciliationSettings settings(String... billers) {
        return new ReconciliationSettings() {
            @Override
            public ZoneId zone() {
                return ZoneId.of("Africa/Cairo");
            }

            @Override
            public List<String> billers() {
                return List.of(billers);
            }
        };
    }

    /** Runs the callback directly, without a database. */
    private static final class DirectTransactions extends TransactionTemplate {

        @Override
        public <T> T execute(org.springframework.transaction.support.TransactionCallback<T> action) {
            return action.doInTransaction(new SimpleTransactionStatus());
        }
    }

    /** AquaCo's file cannot be read; the others come from the store. */
    private record BrokenAquaCoFiles(InMemoryReconciliationStore store)
            implements com.paylink.reconciliation.port.out.SettlementFileSource {

        @Override
        public java.util.Optional<SettlementFile> load(String billerCode, LocalDate settlementDate) {
            if ("AQUACO".equals(billerCode)) {
                throw new DomainException("INVALID_SETTLEMENT_FILE", "Settlement file aquaco broken");
            }
            return store.load(billerCode, settlementDate);
        }
    }
}
