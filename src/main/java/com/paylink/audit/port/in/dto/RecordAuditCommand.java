package com.paylink.audit.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * Who did what, to which entity, when (the time is added by Audit) and why.
 * {@code amount} is null for actions that move no money.
 */
public record RecordAuditCommand(
        UUID actorId,
        String actorRole,
        AuditAction action,
        String entityType,
        String entityId,
        Money amount,
        String reason) {
}
