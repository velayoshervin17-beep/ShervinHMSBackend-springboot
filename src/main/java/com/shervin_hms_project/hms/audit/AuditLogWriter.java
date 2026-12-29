package com.shervin_hms_project.hms.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Persists audit rows with explicit transaction behavior. */
@Component
@RequiredArgsConstructor
public class AuditLogWriter {

    private final AuditLogRepository auditLogRepository;

    /** Success audit rows join the business transaction; an audit failure rolls the business action back. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void write(AuditLog auditLog) {
        auditLogRepository.save(auditLog);
    }

    /** Failure/denied rows survive a business transaction rollback. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void writeIndependent(AuditLog auditLog) {
        auditLogRepository.save(auditLog);
    }
}
