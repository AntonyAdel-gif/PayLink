package com.paylink.audit.adapter.out.persistence;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.paylink.audit.domain.AuditCriteria;
import com.paylink.audit.domain.AuditRecord;
import com.paylink.audit.port.out.AuditLogRepository;
import com.paylink.common.domain.Money;

/** Implements {@link AuditLogRepository} with Spring Data JPA on the audit schema. */
@Component
class AuditLogPersistenceAdapter implements AuditLogRepository {

    private final AuditLogJpaRepository jpa;

    AuditLogPersistenceAdapter(AuditLogJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void append(AuditRecord record) {
        Money amount = record.amount();
        jpa.save(new AuditLogEntity(
                record.id(),
                record.actorId(),
                record.actorRole(),
                record.action(),
                record.entityType(),
                record.entityId(),
                amount == null ? null : amount.amount(),
                amount == null ? null : amount.currency(),
                record.reason(),
                record.occurredAt()));
    }

    @Override
    public List<AuditRecord> search(AuditCriteria criteria, int limit) {
        PageRequest firstPage = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "occurredAt"));
        return jpa.findAll(matching(criteria), firstPage).stream()
                .map(AuditLogPersistenceAdapter::toDomain)
                .toList();
    }

    private static Specification<AuditLogEntity> matching(AuditCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.actorId() != null) {
                predicates.add(cb.equal(root.get("actorId"), criteria.actorId()));
            }
            if (criteria.entityType() != null) {
                predicates.add(cb.equal(root.get("entityType"), criteria.entityType()));
            }
            if (criteria.entityId() != null) {
                predicates.add(cb.equal(root.get("entityId"), criteria.entityId()));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), criteria.to()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static AuditRecord toDomain(AuditLogEntity e) {
        Money amount = e.getAmount() == null ? null : new Money(e.getAmount(), e.getCurrency());
        return new AuditRecord(e.getId(), e.getActorId(), e.getActorRole(), e.getAction(), e.getEntityType(),
                e.getEntityId(), amount, e.getReason(), e.getOccurredAt());
    }
}
