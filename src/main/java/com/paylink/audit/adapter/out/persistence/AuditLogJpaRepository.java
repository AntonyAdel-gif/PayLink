package com.paylink.audit.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Spring Data access to {@code audit.audit_logs}. Used only by {@link AuditLogPersistenceAdapter}. */
interface AuditLogJpaRepository extends JpaRepository<AuditLogEntity, UUID>,
        JpaSpecificationExecutor<AuditLogEntity> {
}
