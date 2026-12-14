package com.paylink.audit.domain;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.DomainException;

/** Filters for searching the audit log. A null field is ignored. */
public record AuditCriteria(UUID actorId, String entityType, String entityId, Instant from, Instant to) {

    public AuditCriteria {
        if (from != null && to != null && from.isAfter(to)) {
            throw new DomainException("AUDIT_INVALID_PERIOD", "'from' must not be after 'to'");
        }
    }
}
