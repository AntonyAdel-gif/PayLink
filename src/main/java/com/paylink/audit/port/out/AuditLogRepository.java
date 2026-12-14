package com.paylink.audit.port.out;

import java.util.List;

import com.paylink.audit.domain.AuditCriteria;
import com.paylink.audit.domain.AuditRecord;

/** Stores audit records in the audit schema. Append-only: there is no update or delete. */
public interface AuditLogRepository {

    void append(AuditRecord record);

    /** Records matching the criteria, newest first, at most {@code limit} of them. */
    List<AuditRecord> search(AuditCriteria criteria, int limit);
}
