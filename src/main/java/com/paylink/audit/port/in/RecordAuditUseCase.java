package com.paylink.audit.port.in;

import com.paylink.audit.port.in.dto.RecordAuditCommand;

/**
 * FR-25: write an audit record. Runs in the caller's transaction, so a money movement and its audit record
 * commit together (ADR-0003 rule 5).
 */
public interface RecordAuditUseCase {

    void record(RecordAuditCommand command);
}
