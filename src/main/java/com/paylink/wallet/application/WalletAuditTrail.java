package com.paylink.wallet.application;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.common.domain.Money;
import com.paylink.wallet.port.out.UserAccountRepository;

/**
 * Writes the Wallet module's audit records through Audit's port (FR-25). Called inside the same transaction as
 * the change it records, so both commit together (ADR-0003 rule 5).
 *
 * <p>The actor's role is looked up from the user; a null actor means an automatic action (SYSTEM).
 */
@Component
class WalletAuditTrail {

    static final String SYSTEM_ROLE = "SYSTEM";
    static final String UNKNOWN_ROLE = "UNKNOWN";

    static final String ENTITY_USER = "USER";
    static final String ENTITY_WALLET = "WALLET";
    static final String ENTITY_PAYMENT = "PAYMENT";
    static final String ENTITY_REFUND_REQUEST = "REFUND_REQUEST";

    private final RecordAuditUseCase recordAudit;
    private final UserAccountRepository users;

    WalletAuditTrail(RecordAuditUseCase recordAudit, UserAccountRepository users) {
        this.recordAudit = recordAudit;
        this.users = users;
    }

    void record(UUID actorId, AuditAction action, String entityType, Object entityId, Money amount, String reason) {
        recordAudit.record(new RecordAuditCommand(
                actorId, roleOf(actorId), action, entityType, String.valueOf(entityId), amount, reason));
    }

    private String roleOf(UUID actorId) {
        if (actorId == null) {
            return SYSTEM_ROLE;
        }
        return users.findById(actorId).map(user -> user.getRole().name()).orElse(UNKNOWN_ROLE);
    }
}
