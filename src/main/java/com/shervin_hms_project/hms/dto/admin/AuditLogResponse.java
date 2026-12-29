package com.shervin_hms_project.hms.dto.admin;

import java.time.LocalDateTime;
import java.util.Map;

public record AuditLogResponse(
        Long id,
        LocalDateTime createdAt,
        String username,
        String module,
        String action,
        String entityType,
        Long entityId,
        String description,
        String status,
        String ipAddress,
        Map<String, Object> oldValues,
        Map<String, Object> newValues
) {
}
