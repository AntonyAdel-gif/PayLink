package com.paylink.fraud.application;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;

/**
 * Writes the Fraud Checks module's audit records through Audit's port (FR-24, FR-25), in the same transaction
 * as the change. Limits are changed only by admins. (The velocity block itself is audited by the Wallet module,
 * which owns the account.)
 */
@Component
class FraudAuditTrail {

    static final String ADMIN_ROLE = "ADMIN";
    static final String ENTITY_LIMITS = "LIMITS";

    private final RecordAuditUseCase recordAudit;

    FraudAuditTrail(RecordAuditUseCase recordAudit) {
        this.recordAudit = recordAudit;
    }

    void limitsChanged(UUID actorId, String reason) {
        recordAudit.record(new RecordAuditCommand(actorId, ADMIN_ROLE, AuditAction.LIMITS_CHANGED, ENTITY_LIMITS,
                ENTITY_LIMITS, null, reason));
    }
}
