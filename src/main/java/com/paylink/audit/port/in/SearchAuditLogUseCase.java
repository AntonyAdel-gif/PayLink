package com.paylink.audit.port.in;

import java.util.List;

import com.paylink.audit.port.in.dto.AuditLogView;
import com.paylink.audit.port.in.dto.AuditSearchQuery;

/** FR-25: admin and support read the audit log. */
public interface SearchAuditLogUseCase {

    List<AuditLogView> search(AuditSearchQuery query);
}
