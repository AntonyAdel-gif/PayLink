package com.paylink.audit.port.in.dto;

import java.time.Instant;
import java.util.UUID;

/** Filters for the audit log; null fields are ignored. */
public record AuditSearchQuery(UUID actorId, String entityType, String entityId, Instant from, Instant to) {
}
