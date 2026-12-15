package com.paylink.audit.adapter.in.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.audit.port.in.SearchAuditLogUseCase;
import com.paylink.audit.port.in.dto.AuditLogView;
import com.paylink.audit.port.in.dto.AuditSearchQuery;

/** FR-25: admin and support search the audit log. Every filter is optional. */
@RestController
@RequestMapping("/api/v1/audit-logs")
class AuditLogController {

    private final SearchAuditLogUseCase searchAuditLog;

    AuditLogController(SearchAuditLogUseCase searchAuditLog) {
        this.searchAuditLog = searchAuditLog;
    }

    @GetMapping
    List<AuditLogView> search(
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return searchAuditLog.search(new AuditSearchQuery(actorId, entityType, entityId, from, to));
    }
}
