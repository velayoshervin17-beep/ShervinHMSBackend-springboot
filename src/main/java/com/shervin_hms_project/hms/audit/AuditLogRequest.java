package com.shervin_hms_project.hms.audit;

import lombok.Builder;
import lombok.Getter;

import java.util.Map;

/**
 * The audit event "body" built by business services or the {@code @Audited} aspect.
 *
 * <p>Actor fields are optional hints only. {@code AuditServiceImpl} always prefers the
 * authenticated SecurityContext user; the supplied {@code userId}/{@code username} are used
 * only for unauthenticated flows such as public registration or system seeding.</p>
 */
@Getter
@Builder
public class AuditLogRequest {
    private final String module;
    private final String action;
    private final String description;
    private final String entityType;
    private final Long entityId;

    private final Long userId;
    private final String username;

    @Builder.Default
    private final Map<String, Object> oldValues = Map.of();

    @Builder.Default
    private final Map<String, Object> newValues = Map.of();

    @Builder.Default
    private final AuditStatus status = AuditStatus.SUCCESS;

    private final String correlationId;
}
