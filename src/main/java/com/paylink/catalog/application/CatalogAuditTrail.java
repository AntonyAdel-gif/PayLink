package com.paylink.catalog.application;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Writes the Biller Catalog's audit records through Audit's port (FR-6, FR-25). Called inside the same transaction
 * as the change it records, so both commit together (ADR-0003 rule 5). Billers and services are changed only by
 * admins.
 */
@Component
class CatalogAuditTrail {

    static final String ADMIN_ROLE = "ADMIN";
    static final String ENTITY_BILLER = "BILLER";
    static final String ENTITY_SERVICE = "SERVICE";

    private final RecordAuditUseCase recordAudit;

    CatalogAuditTrail(RecordAuditUseCase recordAudit) {
        this.recordAudit = recordAudit;
    }

    void record(UUID actorId, AuditAction action, String entityType, Object entityId, String reason) {
        recordAudit.record(new RecordAuditCommand(
                actorId, ADMIN_ROLE, action, entityType, String.valueOf(entityId), null, reason));
    }
}
