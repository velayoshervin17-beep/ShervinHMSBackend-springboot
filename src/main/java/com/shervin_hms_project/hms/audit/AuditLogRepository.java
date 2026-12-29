package com.shervin_hms_project.hms.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    @Query("select distinct l.module from AuditLog l order by l.module")
    List<String> findModules();

    List<AuditLog> findByEntityTypeAndEntityIdAndStatusOrderByIdDesc(String entityType, Long entityId, String status);
}
