package com.shervin_hms_project.hms.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogWriter auditLogWriter;
    private final AuditContext auditContext;
    private final AuditValueSanitizer auditValueSanitizer;

    @Override
    public void log(AuditLogRequest request) {
        if (request == null) {
            return;
        }

        AuditStatus status = request.getStatus() == null ? AuditStatus.SUCCESS : request.getStatus();
        AuditLog auditLog = AuditLog.builder()
                .userId(resolveUserId(request))
                .username(resolveUsername(request))
                .module(requireText(request.getModule(), "module", 100))
                .action(requireText(request.getAction(), "action", 100))
                .entityType(AuditContext.truncate(request.getEntityType(), 100))
                .entityId(request.getEntityId())
                .description(AuditContext.truncate(request.getDescription(), 4000))
                .oldValues(auditValueSanitizer.sanitize(request.getOldValues()))
                .newValues(auditValueSanitizer.sanitize(request.getNewValues()))
                .status(status.name())
                .ipAddress(auditContext.ipAddress())
                .userAgent(auditContext.userAgent())
                .correlationId(resolveCorrelationId(request))
                .createdAt(LocalDateTime.now())
                .build();

        if (status == AuditStatus.FAILED || status == AuditStatus.DENIED) {
            auditLogWriter.writeIndependent(auditLog);
        } else {
            auditLogWriter.write(auditLog);
        }
    }

    private Long resolveUserId(AuditLogRequest request) {
        Long currentUserId = auditContext.currentUserId();
        return currentUserId != null ? currentUserId : request.getUserId();
    }

    private String resolveUsername(AuditLogRequest request) {
        String currentUsername = auditContext.currentUsername();
        if (currentUsername != null && !currentUsername.isBlank()) {
            return AuditContext.truncate(currentUsername, 150);
        }
        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            return AuditContext.truncate(request.getUsername(), 150);
        }
        return "SYSTEM";
    }

    private String resolveCorrelationId(AuditLogRequest request) {
        String supplied = request.getCorrelationId();
        if (supplied != null && !supplied.isBlank()) {
            return AuditContext.truncate(supplied, 100);
        }
        return auditContext.correlationId();
    }

    private String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Audit " + field + " is required");
        }
        return AuditContext.truncate(value, maxLength);
    }
}
