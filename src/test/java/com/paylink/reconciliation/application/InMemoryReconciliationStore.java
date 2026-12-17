package com.paylink.reconciliation.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.reconciliation.domain.PaymentOutcome;
import com.paylink.reconciliation.domain.ReconciliationReport;
import com.paylink.reconciliation.domain.SettlementFile;
import com.paylink.reconciliation.port.out.PaymentOutcomeRepository;
import com.paylink.reconciliation.port.out.ProcessedEventRepository;
import com.paylink.reconciliation.port.out.ReconciliationReportRepository;
import com.paylink.reconciliation.port.out.SettlementEventPublisher;
import com.paylink.reconciliation.port.out.SettlementFileSource;

/** In-memory fakes of every Reconciliation port.out, for the application-service tests. */
class InMemoryReconciliationStore implements PaymentOutcomeRepository, ProcessedEventRepository,
        ReconciliationReportRepository, SettlementFileSource, SettlementEventPublisher {

    final Map<String, PaymentOutcome> outcomes = new LinkedHashMap<>();
    final Set<UUID> processed = new HashSet<>();
    final Map<UUID, ReconciliationReport> reports = new LinkedHashMap<>();
    final Map<String, SettlementFile> files = new LinkedHashMap<>();
    final List<SettlementMatchedEvent> published = new ArrayList<>();
    int saves;

    @Override
    public Optional<PaymentOutcome> findByReference(String paymentReference) {
        return Optional.ofNullable(outcomes.get(paymentReference));
    }

    @Override
    public void save(PaymentOutcome outcome) {
        saves++;
        outcomes.put(outcome.paymentReference(), outcome);
    }

    @Override
    public List<PaymentOutcome> findByBillerAndDate(String billerCode, LocalDate date) {
        return outcomes.values().stream()
                .filter(o -> o.billerCode().equals(billerCode) && o.paymentDate().equals(date)).toList();
    }

    @Override
    public List<PaymentOutcome> findByReferences(Collection<String> paymentReferences) {
        return paymentReferences.stream().filter(outcomes::containsKey).map(outcomes::get).toList();
    }

    @Override
    public boolean markProcessed(UUID eventId, Instant processedAt) {
        return processed.add(eventId);
    }

    @Override
    public void save(ReconciliationReport report, SettlementFile file) {
        reports.put(report.id(), report);
    }

    @Override
    public Optional<ReconciliationReport> findById(UUID reportId) {
        return Optional.ofNullable(reports.get(reportId));
    }

    @Override
    public List<ReconciliationReport> findBySettlementDate(LocalDate settlementDate) {
        return reports.values().stream().filter(r -> r.settlementDate().equals(settlementDate)).toList();
    }

    @Override
    public Optional<SettlementFile> load(String billerCode, LocalDate settlementDate) {
        return Optional.ofNullable(files.get(billerCode + "/" + settlementDate));
    }

    @Override
    public void publish(SettlementMatchedEvent event) {
        published.add(event);
    }

    void addFile(SettlementFile file) {
        files.put(file.billerCode() + "/" + file.settlementDate(), file);
    }
}
