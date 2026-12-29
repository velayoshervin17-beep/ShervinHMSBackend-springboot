package com.shervin_hms_project.hms.controller.admin;

import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.dto.admin.AuditLogResponse;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.service.admin.AuditLogQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Read only: audit rows are never changed or deleted through the API. */
@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogQueryService auditLogQueryService;

    @GetMapping
    @PreAuthorize("@rbac.can('AUDIT_LOGS', 'VIEW')")
    public PageResponse<AuditLogResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) AuditStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return auditLogQueryService.search(q, module, status, from, to, page, size);
    }

    @GetMapping("/modules")
    @PreAuthorize("@rbac.can('AUDIT_LOGS', 'VIEW')")
    public List<String> getModules() {
        return auditLogQueryService.getModules();
    }
}
