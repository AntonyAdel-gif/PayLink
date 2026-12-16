package com.paylink.fees.application;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Writes the Fees module's audit records through Audit's port (FR-24, FR-25). Called inside the same transaction
 * as the change it records, so both commit together (ADR-0003 rule 5). Fee rules and promotions are changed only
 * by admins.
 */
@Component
class FeesAuditTrail {

    static final String ADMIN_ROLE = "ADMIN";
    static final String ENTITY_FEE_RULE = "FEE_RULE";
    static final String ENTITY_PROMOTION = "PROMOTION";

    private final RecordAuditUseCase recordAudit;

    FeesAuditTrail(RecordAuditUseCase recordAudit) {
        this.recordAudit = recordAudit;
    }

    void record(UUID actorId, AuditAction action, String entityType, Object entityId, String reason) {
        recordAudit.record(new RecordAuditCommand(
                actorId, ADMIN_ROLE, action, entityType, String.valueOf(entityId), null, reason));
    }
}
