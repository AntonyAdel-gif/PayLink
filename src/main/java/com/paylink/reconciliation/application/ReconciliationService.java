package com.paylink.reconciliation.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.NotFoundException;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.reconciliation.domain.PaymentOutcome;
import com.paylink.reconciliation.domain.Reconciler;
import com.paylink.reconciliation.domain.ReconciliationReport;
import com.paylink.reconciliation.domain.ReconciliationResult;
import com.paylink.reconciliation.domain.SettlementFile;
import com.paylink.reconciliation.domain.SettlementRecord;
import com.paylink.reconciliation.port.in.GetReconciliationReportUseCase;
import com.paylink.reconciliation.port.in.RunNightlyReconciliationUseCase;
import com.paylink.reconciliation.port.in.RunReconciliationUseCase;
import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;
import com.paylink.reconciliation.port.out.PaymentOutcomeRepository;
import com.paylink.reconciliation.port.out.ReconciliationReportRepository;
import com.paylink.reconciliation.port.out.ReconciliationSettings;
import com.paylink.reconciliation.port.out.SettlementEventPublisher;
import com.paylink.reconciliation.port.out.SettlementFileSource;

/**
 * FR-26: compares a biller's settlement file with PayLink's payments and saves a report of the differences
 * (hard case 7). Differences are only flagged for support. The one automatic change is an Unknown payment the
 * file lists as paid: a {@code settlement.matched} event asks Payment Processing to complete it.
 *
 * <p>The events are sent before the report is committed. If sending fails, nothing is saved and the run can be
 * repeated; if the commit fails after sending, the run is repeated and Payment ignores the second event.
 */
@Service
public class ReconciliationService
        implements RunReconciliationUseCase, RunNightlyReconciliationUseCase, GetReconciliationReportUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ReconciliationService.class);

    private final SettlementFileSource files;
    private final PaymentOutcomeRepository outcomes;
    private final ReconciliationReportRepository reports;
    private final SettlementEventPublisher events;
    private final ReconciliationSettings settings;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public ReconciliationService(SettlementFileSource files, PaymentOutcomeRepository outcomes,
            ReconciliationReportRepository reports, SettlementEventPublisher events,
            ReconciliationSettings settings, TransactionTemplate transactions, Clock clock) {
        this.files = files;
        this.outcomes = outcomes;
        this.reports = reports;
        this.events = events;
        this.settings = settings;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ReconciliationReportView run(String billerCode, LocalDate settlementDate) {
        String biller = normalise(billerCode);
        if (settlementDate == null) {
            throw new DomainException("SETTLEMENT_DATE_REQUIRED", "The settlement date is required");
        }
        SettlementFile file = files.load(biller, settlementDate)
                .orElseThrow(() -> new NotFoundException("Settlement file", biller + " " + settlementDate));
        return reconcile(file);
    }

    /** Each biller in its own transaction: a bad or missing file from one biller does not stop the others. */
    @Override
    public List<ReconciliationReportView> runAll(LocalDate settlementDate) {
        List<ReconciliationReportView> done = new ArrayList<>();
        for (String biller : settings.billers()) {
            try {
                ReconciliationReportView report = transactions.execute(status -> files
                        .load(normalise(biller), settlementDate).map(this::reconcile).orElse(null));
                if (report == null) {
                    LOG.warn("No settlement file from {} for {}; reconciliation skipped", biller, settlementDate);
                } else {
                    done.add(report);
                }
            } catch (DomainException | IllegalStateException ex) {
                LOG.error("Reconciliation of {} for {} failed: {}", biller, settlementDate, ex.getMessage());
            }
        }
        return done;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReconciliationReportView> findById(UUID reportId) {
        return reports.findById(reportId).map(ReconciliationViews::view);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationReportView> findBySettlementDate(LocalDate settlementDate) {
        return reports.findBySettlementDate(settlementDate).stream().map(ReconciliationViews::view).toList();
    }

    private ReconciliationReportView reconcile(SettlementFile file) {
        Map<String, PaymentOutcome> payments = new LinkedHashMap<>();
        outcomes.findByBillerAndDate(file.billerCode(), file.settlementDate())
                .forEach(p -> payments.put(p.paymentReference(), p));
        List<String> listed = file.records().stream().map(SettlementRecord::paymentReference).distinct().toList();
        outcomes.findByReferences(listed).forEach(p -> payments.putIfAbsent(p.paymentReference(), p));

        ReconciliationResult result = Reconciler.reconcile(file, payments.values());
        Instant now = clock.instant();
        ReconciliationReport report = ReconciliationReport.of(file, result, now);
        reports.save(report, file);
        for (SettlementRecord paid : result.toConfirm()) {
            events.publish(SettlementMatchedEvent.of(now, paid.paymentReference(), file.billerCode(),
                    emptyToNull(paid.billerReference()), file.settlementDate()));
        }
        LOG.info("Reconciled {} for {}: {} matched, {} difference(s), {} Unknown payment(s) confirmed",
                file.billerCode(), file.settlementDate(), result.matched(), result.differences().size(),
                result.toConfirm().size());
        return ReconciliationViews.view(report);
    }

    private static String normalise(String billerCode) {
        if (billerCode == null || billerCode.isBlank()) {
            throw new DomainException("BILLER_CODE_REQUIRED", "The biller code is required");
        }
        return billerCode.strip().toUpperCase(Locale.ROOT);
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
