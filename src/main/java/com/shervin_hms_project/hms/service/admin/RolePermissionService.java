package com.shervin_hms_project.hms.service.admin;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.config.RbacCatalog;
import com.shervin_hms_project.hms.dto.admin.PermissionEntry;
import com.shervin_hms_project.hms.dto.admin.PermissionUpdateRequest;
import com.shervin_hms_project.hms.dto.admin.RoleResponse;
import com.shervin_hms_project.hms.dto.auth.RoleDto;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.RolePermission;
import com.shervin_hms_project.hms.entity.RolePermissionAction;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.service.RbacResponseMapper;
import com.shervin_hms_project.hms.util.StaffRoleCatalog;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class RolePermissionService {

    private static final Logger log = LoggerFactory.getLogger(RolePermissionService.class);
    private static final Set<String> CATALOG_MODULES = RbacCatalog.MODULES.stream()
            .map(RbacCatalog.ModuleDef::code)
            .collect(Collectors.toUnmodifiableSet());

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final RbacResponseMapper rbacResponseMapper;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<RoleResponse> getRoles() {
        return roleRepository.findAll(Sort.by("id")).stream()
                .filter(role -> !StaffRoleCatalog.NO_ROLE.equalsIgnoreCase(role.getName()))
                .map(role -> new RoleResponse(role.getId(), role.getName(), role.getDescription(),
                        userRepository.countByRoleId(role.getId()), rbacResponseMapper.toRoleDto(role).getPermissions()))
                .toList();
    }

    @Transactional
    public RoleDto updatePermissions(Long roleId, PermissionUpdateRequest request) {
        Map<String, Object> oldValues = Map.of();

        try {
            Role role = roleRepository.findDetailedById(roleId)
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Role not found"));

            if (RbacCatalog.ROLE_SUPER_ADMIN.equalsIgnoreCase(role.getName())) {
                throw new ResponseStatusException(BAD_REQUEST, "SUPER_ADMIN permissions cannot be modified");
            }
            if (StaffRoleCatalog.NO_ROLE.equalsIgnoreCase(role.getName())) {
                throw new ResponseStatusException(BAD_REQUEST, "An account without a role cannot have permissions");
            }

            oldValues = snapshot(role);
            Map<String, PermissionEntry> requestedByModule = normalizeRequest(request);
            applyPermissions(role, requestedByModule);
            roleRepository.saveAndFlush(role);

            Map<String, Object> newValues = snapshot(role);
            auditService.log(AuditLogRequest.builder()
                    .module("ROLES_PERMISSIONS")
                    .action("UPDATE_PERMISSIONS")
                    .entityType("ROLE")
                    .entityId(roleId)
                    .description("Updated permissions for role " + role.getName())
                    .oldValues(oldValues)
                    .newValues(newValues)
                    .status(AuditStatus.SUCCESS)
                    .build());

            return rbacResponseMapper.toRoleDto(role);
        } catch (RuntimeException ex) {
            auditFailure(roleId, oldValues, request, ex);
            throw ex;
        }
    }

    private Map<String, PermissionEntry> normalizeRequest(PermissionUpdateRequest request) {
        if (request == null || request.getPermissions() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "permissions are required");
        }

        Map<String, PermissionEntry> result = new LinkedHashMap<>();
        for (PermissionEntry entry : request.getPermissions()) {
            if (entry == null) {
                throw new ResponseStatusException(BAD_REQUEST, "Permission entry is required");
            }

            String module = normalizeCode(entry.getModule());
            if (!CATALOG_MODULES.contains(module)) {
                throw new ResponseStatusException(BAD_REQUEST, "Unknown module: " + entry.getModule());
            }
            if (result.containsKey(module)) {
                throw new ResponseStatusException(BAD_REQUEST, "Duplicate module: " + module);
            }
            if (entry.getEnabled() == null) {
                throw new ResponseStatusException(BAD_REQUEST, "enabled is required for module " + module);
            }
            if (entry.getActions() == null) {
                throw new ResponseStatusException(BAD_REQUEST, "actions are required for module " + module);
            }

            Map<String, Boolean> actions = new LinkedHashMap<>();
            for (Map.Entry<String, Boolean> action : entry.getActions().entrySet()) {
                String actionCode = normalizeCode(action.getKey());
                if (!RbacCatalog.ACTIONS.contains(actionCode)) {
                    throw new ResponseStatusException(BAD_REQUEST, "Unknown action: " + action.getKey());
                }
                if (action.getValue() == null) {
                    throw new ResponseStatusException(BAD_REQUEST, "Action value is required for " + actionCode);
                }
                if (actions.containsKey(actionCode)) {
                    throw new ResponseStatusException(BAD_REQUEST, "Duplicate action: " + actionCode);
                }
                actions.put(actionCode, action.getValue());
            }
            // Write and the special action include Read.
            if (Boolean.TRUE.equals(actions.get("WRITE")) || Boolean.TRUE.equals(actions.get("MANAGE"))) {
                actions.put("VIEW", true);
            }

            result.put(module, PermissionEntry.builder()
                    .module(module)
                    .enabled(entry.getEnabled())
                    .actions(actions)
                    .build());
        }
        return result;
    }

    private void applyPermissions(Role role, Map<String, PermissionEntry> requestedByModule) {
        if (role.getPermissions() == null) {
            role.setPermissions(new ArrayList<>());
        }

        Map<String, RolePermission> existingByModule = new LinkedHashMap<>();
        for (RolePermission permission : role.getPermissions()) {
            if (permission.getModule() != null) {
                existingByModule.put(permission.getModule(), permission);
            }
        }

        List<RolePermission> desiredPermissions = new ArrayList<>();
        for (RbacCatalog.ModuleDef module : RbacCatalog.MODULES) {
            RolePermission permission = existingByModule.get(module.code());
            boolean existed = permission != null;
            if (permission == null) {
                permission = RolePermission.builder()
                        .role(role)
                        .module(module.code())
                        .enabled(false)
                        .actions(new ArrayList<>())
                        .build();
            }
            permission.setRole(role);
            permission.setModule(module.code());

            PermissionEntry requested = requestedByModule.get(module.code());
            permission.setEnabled(requested != null
                    ? Boolean.TRUE.equals(requested.getEnabled())
                    : existed && Boolean.TRUE.equals(permission.getEnabled()));

            Map<String, RolePermissionAction> existingActions = new LinkedHashMap<>();
            if (permission.getActions() != null) {
                for (RolePermissionAction action : permission.getActions()) {
                    if (action.getAction() != null) {
                        existingActions.put(action.getAction(), action);
                    }
                }
            }

            List<RolePermissionAction> desiredActions = new ArrayList<>();
            for (String actionCode : RbacCatalog.ACTIONS) {
                RolePermissionAction action = existingActions.get(actionCode);
                if (action == null) {
                    action = RolePermissionAction.builder()
                            .rolePermission(permission)
                            .action(actionCode)
                            .allowed(false)
                            .build();
                }
                action.setRolePermission(permission);
                action.setAction(actionCode);

                boolean allowed = requested != null && requested.getActions().containsKey(actionCode)
                        ? Boolean.TRUE.equals(requested.getActions().get(actionCode))
                        : existed && Boolean.TRUE.equals(action.getAllowed());

                action.setAllowed(allowed);
                desiredActions.add(action);
            }

            if (permission.getActions() == null) {
                permission.setActions(new ArrayList<>());
            }
            permission.getActions().removeIf(action ->
                    action.getAction() != null && !RbacCatalog.ACTIONS.contains(action.getAction()));
            for (RolePermissionAction action : desiredActions) {
                if (!permission.getActions().contains(action)) {
                    permission.getActions().add(action);
                }
            }
            desiredPermissions.add(permission);
        }

        role.getPermissions().removeIf(permission ->
                permission.getModule() != null && !CATALOG_MODULES.contains(permission.getModule()));
        for (RolePermission permission : desiredPermissions) {
            if (!role.getPermissions().contains(permission)) {
                role.getPermissions().add(permission);
            }
        }
    }

    private Map<String, Object> snapshot(Role role) {
        Map<String, RolePermission> permissionByModule = new LinkedHashMap<>();
        if (role.getPermissions() != null) {
            for (RolePermission permission : role.getPermissions()) {
                if (permission.getModule() != null) {
                    permissionByModule.put(permission.getModule(), permission);
                }
            }
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        for (RbacCatalog.ModuleDef module : RbacCatalog.MODULES) {
            RolePermission permission = permissionByModule.get(module.code());
            Map<String, RolePermissionAction> actionByCode = new LinkedHashMap<>();
            if (permission != null && permission.getActions() != null) {
                for (RolePermissionAction action : permission.getActions()) {
                    if (action.getAction() != null) {
                        actionByCode.put(action.getAction(), action);
                    }
                }
            }

            Map<String, Boolean> actions = new LinkedHashMap<>();
            for (String actionCode : RbacCatalog.ACTIONS) {
                RolePermissionAction action = actionByCode.get(actionCode);
                actions.put(actionCode, action != null && Boolean.TRUE.equals(action.getAllowed()));
            }

            Map<String, Object> moduleValue = new LinkedHashMap<>();
            moduleValue.put("enabled", permission != null && Boolean.TRUE.equals(permission.getEnabled()));
            moduleValue.put("actions", actions);
            snapshot.put(module.code(), moduleValue);
        }
        return snapshot;
    }

    private void auditFailure(Long roleId, Map<String, Object> oldValues,
                              PermissionUpdateRequest request, RuntimeException ex) {
        Map<String, Object> attemptedValues = new LinkedHashMap<>();
        if (request != null && request.getPermissions() != null) {
            attemptedValues.put("modules", request.getPermissions().stream()
                    .filter(Objects::nonNull)
                    .map(PermissionEntry::getModule)
                    .filter(Objects::nonNull)
                    .toList());
        }

        try {
            auditService.log(AuditLogRequest.builder()
                    .module("ROLES_PERMISSIONS")
                    .action("UPDATE_PERMISSIONS")
                    .entityType("ROLE")
                    .entityId(roleId)
                    .description("Failed to update permissions: " + safeReason(ex))
                    .oldValues(oldValues)
                    .newValues(attemptedValues)
                    .status(AuditStatus.FAILED)
                    .build());
        } catch (Exception auditEx) {
            log.warn("Could not write failed permission-update audit for role {}", roleId, auditEx);
        }
    }

    private String normalizeCode(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private String safeReason(RuntimeException ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }
}
