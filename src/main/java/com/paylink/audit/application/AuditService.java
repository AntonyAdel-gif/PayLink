package com.paylink.audit.application;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.audit.domain.AuditCriteria;
import com.paylink.audit.domain.AuditRecord;
import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.SearchAuditLogUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.AuditLogView;
import com.paylink.audit.port.in.dto.AuditSearchQuery;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.audit.port.out.AuditLogRepository;

/**
 * Writes and searches the audit log (FR-25).
 *
 * <p>{@link #record} joins the caller's transaction (REQUIRED), so a money movement and its audit record commit or
 * roll back together (ADR-0003 rule 5).
 */
@Service
public class AuditService implements RecordAuditUseCase, SearchAuditLogUseCase {

    /** Most records one search returns, so a broad search cannot load the whole table. */
    static final int MAX_RESULTS = 500;

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(RecordAuditCommand command) {
        if (command.action() == null) {
            throw new IllegalArgumentException("action is required");
        }
        repository.append(AuditRecord.create(
                command.actorId(),
                command.actorRole(),
                command.action().name(),
                command.entityType(),
                command.entityId(),
                command.amount(),
                command.reason(),
                clock.instant()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditLogView> search(AuditSearchQuery query) {
        AuditCriteria criteria = new AuditCriteria(
                query.actorId(), query.entityType(), query.entityId(), query.from(), query.to());
        return repository.search(criteria, MAX_RESULTS).stream()
                .map(AuditService::toView)
                .toList();
    }

    private static AuditLogView toView(AuditRecord record) {
        return new AuditLogView(
                record.id(),
                record.actorId(),
                record.actorRole(),
                AuditAction.valueOf(record.action()),
                record.entityType(),
                record.entityId(),
                record.amount(),
                record.reason(),
                record.occurredAt());
    }
}
