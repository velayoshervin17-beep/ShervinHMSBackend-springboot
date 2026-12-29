package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.RolePermissionAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolePermissionActionRepository extends JpaRepository<RolePermissionAction, Long> {

    @Query("""
            select count(a) > 0 from RolePermissionAction a
            where a.rolePermission.role.id = :roleId
              and a.rolePermission.module = :module
              and a.rolePermission.enabled = true
              and a.action = :action
              and a.allowed = true
            """)
    boolean isAllowed(@Param("roleId") Long roleId, @Param("module") String module, @Param("action") String action);
}
