package com.shervin_hms_project.hms.security.event;

import com.shervin_hms_project.hms.audit.AuditContext;
import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SecurityEventService {

    private final SecurityEventWriter securityEventWriter;
    private final AuditContext auditContext;

    public void loginSuccess(String email, Long userId) {
        record(SecurityEventType.LOGIN_SUCCESS, AuditStatus.SUCCESS, userId, email, email, null);
    }

    public void loginFailure(String email, String reason) {
        record(SecurityEventType.LOGIN_FAILED, AuditStatus.FAILED, null, null, email, reason);
    }

    public void accessDenied(String reason) {
        UserPrincipal principal = auditContext.currentPrincipal();
        record(
                SecurityEventType.ACCESS_DENIED,
                AuditStatus.DENIED,
                principal == null ? null : principal.getId(),
                principal == null ? null : principal.getEmail(),
                null,
                reason
        );
    }

    private void record(SecurityEventType type,
                        AuditStatus status,
                        Long userId,
                        String username,
                        String attemptedEmail,
                        String reason) {
        securityEventWriter.write(SecurityEvent.builder()
                .eventType(type.name())
                .userId(userId)
                .username(AuditContext.truncate(username, 150))
                .attemptedEmail(AuditContext.truncate(attemptedEmail, 150))
                .status(status.name())
                .reason(AuditContext.truncate(reason, 255))
                .ipAddress(auditContext.ipAddress())
                .userAgent(auditContext.userAgent())
                .correlationId(auditContext.correlationId())
                .createdAt(LocalDateTime.now())
                .build());
    }
}
