package com.shervin_hms_project.hms.controller.admin;

import com.shervin_hms_project.hms.dto.admin.PermissionUpdateRequest;
import com.shervin_hms_project.hms.dto.admin.RoleResponse;
import com.shervin_hms_project.hms.dto.auth.RoleDto;
import com.shervin_hms_project.hms.service.admin.RolePermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/roles")
@RequiredArgsConstructor
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    @GetMapping
    @PreAuthorize("@rbac.can('ROLES_PERMISSIONS', 'VIEW')")
    public List<RoleResponse> getRoles() {
        return rolePermissionService.getRoles();
    }

    @PutMapping("/{roleId}/permissions")
    @PreAuthorize("@rbac.can('ROLES_PERMISSIONS', 'MANAGE')")
    public RoleDto updatePermissions(@PathVariable Long roleId,
                                     @Valid @RequestBody PermissionUpdateRequest request) {
        return rolePermissionService.updatePermissions(roleId, request);
    }
}
