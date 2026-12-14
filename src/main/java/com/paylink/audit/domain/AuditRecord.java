package com.paylink.audit.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/**
 * One immutable audit record: who did what, to which entity, when and why (FR-25, NFR-5).
 * Records are only ever added, never changed or deleted.
 *
 * <p>{@code actorId} is null only for automatic actions ({@code actorRole} = {@value #SYSTEM_ROLE}), for example
 * a velocity block or a retry. {@code amount} is null for actions that move no money.
 */
public record AuditRecord(
        UUID id,
        UUID actorId,
        String actorRole,
        String action,
        String entityType,
        String entityId,
        Money amount,
        String reason,
        Instant occurredAt) {

    /** Role used for automatic actions that no person started. */
    public static final String SYSTEM_ROLE = "SYSTEM";

    public AuditRecord {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(occurredAt, "occurredAt");
        requireText(actorRole, "actor role");
        requireText(action, "action");
        requireText(entityType, "entity type");
        requireText(entityId, "entity id");
        requireText(reason, "reason");
        if (actorId == null && !SYSTEM_ROLE.equals(actorRole)) {
            throw new DomainException("AUDIT_ACTOR_REQUIRED",
                    "An audit record needs an actor unless the action is automatic (SYSTEM)");
        }
    }

    /** Creates a new record with a fresh id. */
    public static AuditRecord create(UUID actorId, String actorRole, String action, String entityType,
            String entityId, Money amount, String reason, Instant occurredAt) {
        return new AuditRecord(UUID.randomUUID(), actorId, actorRole, action, entityType, entityId, amount, reason,
                occurredAt);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new DomainException("AUDIT_FIELD_REQUIRED", "An audit record needs a " + name);
        }
    }
}
