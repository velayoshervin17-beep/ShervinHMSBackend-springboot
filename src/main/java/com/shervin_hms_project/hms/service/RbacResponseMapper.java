package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.config.RbacCatalog;
import com.shervin_hms_project.hms.dto.auth.PermissionDto;
import com.shervin_hms_project.hms.dto.auth.RoleDto;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.RolePermission;
import com.shervin_hms_project.hms.entity.RolePermissionAction;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** Builds the uniform RBAC response shape used by auth and admin endpoints. */
@Component
public class RbacResponseMapper {

    public RoleDto toRoleDto(Role role) {
        if (role == null) {
            throw new ResponseStatusException(BAD_REQUEST, "User role is required");
        }

        Map<String, RolePermission> permissionByModule = role.getPermissions() == null ? Map.of()
                : role.getPermissions().stream().collect(Collectors.toMap(
                        RolePermission::getModule, permission -> permission, (a, b) -> a));

        boolean superAdmin = RbacCatalog.ROLE_SUPER_ADMIN.equalsIgnoreCase(role.getName());
        List<PermissionDto> permissions = new ArrayList<>();

        for (RbacCatalog.ModuleDef module : RbacCatalog.MODULES) {
            RolePermission rolePermission = permissionByModule.get(module.code());
            Map<String, Boolean> actions = superAdmin
                    ? RbacCatalog.allActions(true)
                    : RbacCatalog.allActions(false);

            if (!superAdmin && rolePermission != null && rolePermission.getActions() != null) {
                for (RolePermissionAction action : rolePermission.getActions()) {
                    if (actions.containsKey(action.getAction())) {
                        actions.put(action.getAction(), Boolean.TRUE.equals(action.getAllowed()));
                    }
                }
            }

            boolean enabled = superAdmin
                    || (rolePermission != null && Boolean.TRUE.equals(rolePermission.getEnabled()));

            permissions.add(PermissionDto.builder()
                    .module(module.code())
                    .label(module.label())
                    .enabled(enabled)
                    .actions(actions)
                    .build());
        }

        return RoleDto.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .permissions(permissions)
                .build();
    }
}
