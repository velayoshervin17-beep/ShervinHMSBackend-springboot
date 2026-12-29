package com.shervin_hms_project.hms.service.admin;

import com.shervin_hms_project.hms.audit.AuditLog;
import com.shervin_hms_project.hms.audit.AuditLogRepository;
import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.dto.admin.AuditLogResponse;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.util.TextValues;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuditLogQueryService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String q, String module, AuditStatus status,
                                                 LocalDate from, LocalDate to, int page, int size) {
        String text = TextValues.trimToNull(q);
        String moduleCode = TextValues.trimToNull(module);
        Specification<AuditLog> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (text != null) {
                String pattern = "%" + text.toLowerCase(Locale.ROOT) + "%";
                all.add(cb.or(cb.like(cb.lower(root.get("username")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }
            if (moduleCode != null) {
                all.add(cb.equal(root.get("module"), moduleCode));
            }
            if (status != null) {
                all.add(cb.equal(root.get("status"), status.name()));
            }
            if (from != null) {
                all.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()));
            }
            if (to != null) {
                all.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay()));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        return PageResponse.of(auditLogRepository.findAll(matching, PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt", "id"))), this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<String> getModules() {
        return auditLogRepository.findModules();
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getCreatedAt(), log.getUsername(), log.getModule(), log.getAction(),
                log.getEntityType(), log.getEntityId(), log.getDescription(), log.getStatus(), log.getIpAddress(),
                log.getOldValues(), log.getNewValues());
    }
}
