package com.paylink.audit.port.in.dto;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** One audit record (FR-25). */
public record AuditLogView(
        UUID id,
        UUID actorId,
        String actorRole,
        AuditAction action,
        String entityType,
        String entityId,
        Money amount,
        String reason,
        Instant occurredAt) {
}
