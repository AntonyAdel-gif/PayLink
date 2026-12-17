package com.paylink.reconciliation.adapter.out.persistence;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.reconciliation.domain.PaymentOutcome;
import com.paylink.reconciliation.domain.ReconciliationReport;
import com.paylink.reconciliation.domain.SettlementFile;
import com.paylink.reconciliation.port.out.PaymentOutcomeRepository;
import com.paylink.reconciliation.port.out.ProcessedEventRepository;
import com.paylink.reconciliation.port.out.ReconciliationReportRepository;

/** The recon schema behind the Reconciliation ports (ADR-0003: only this module reads or writes it). */
@Component
class ReconciliationPersistenceAdapter
        implements PaymentOutcomeRepository, ProcessedEventRepository, ReconciliationReportRepository {

    private final PaymentOutcomeJpaRepository outcomes;
    private final ReconProcessedEventJpaRepository processedEvents;
    private final SettlementFileJpaRepository files;
    private final ReconciliationReportJpaRepository reports;
    private final Clock clock;

    ReconciliationPersistenceAdapter(PaymentOutcomeJpaRepository outcomes,
            ReconProcessedEventJpaRepository processedEvents, SettlementFileJpaRepository files,
            ReconciliationReportJpaRepository reports, Clock clock) {
        this.outcomes = outcomes;
        this.processedEvents = processedEvents;
        this.files = files;
        this.reports = reports;
        this.clock = clock;
    }

    @Override
    public Optional<PaymentOutcome> findByReference(String paymentReference) {
        return outcomes.findById(paymentReference).map(PaymentOutcomeEntity::toDomain);
    }

    @Override
    public void save(PaymentOutcome outcome) {
        boolean isNew = !outcomes.existsById(outcome.paymentReference());
        outcomes.save(PaymentOutcomeEntity.fromDomain(outcome, clock.instant(), isNew));
    }

    @Override
    public List<PaymentOutcome> findByBillerAndDate(String billerCode, LocalDate date) {
        return outcomes.findByBillerCodeAndPaymentDate(billerCode, date).stream()
                .map(PaymentOutcomeEntity::toDomain).toList();
    }

    @Override
    public List<PaymentOutcome> findByReferences(Collection<String> paymentReferences) {
        if (paymentReferences.isEmpty()) {
            return List.of();
        }
        return outcomes.findByPaymentReferenceIn(paymentReferences).stream()
                .map(PaymentOutcomeEntity::toDomain).toList();
    }

    /** As in Notifications: the primary key lets only one of two simultaneous deliveries commit. */
    @Override
    public boolean markProcessed(UUID eventId, Instant processedAt) {
        if (processedEvents.existsById(eventId)) {
            return false;
        }
        processedEvents.save(new ReconProcessedEventEntity(eventId, processedAt));
        return true;
    }

    @Override
    public void save(ReconciliationReport report, SettlementFile file) {
        SettlementFileEntity savedFile = files.save(SettlementFileEntity.fromDomain(file, report.runAt()));
        reports.save(ReconciliationReportEntity.fromDomain(report, savedFile.getId()));
    }

    @Override
    public Optional<ReconciliationReport> findById(UUID reportId) {
        return reports.findById(reportId).map(ReconciliationReportEntity::toDomain);
    }

    @Override
    public List<ReconciliationReport> findBySettlementDate(LocalDate settlementDate) {
        return reports.findBySettlementDateOrderByRunAtDesc(settlementDate).stream()
                .map(ReconciliationReportEntity::toDomain).toList();
    }
}
