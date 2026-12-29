package com.shervin_hms_project.hms.security;

import com.shervin_hms_project.hms.config.RbacCatalog;
import com.shervin_hms_project.hms.repository.RolePermissionActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("rbac")
@RequiredArgsConstructor
public class RbacPermissionEvaluator {

    private final RolePermissionActionRepository rolePermissionActionRepository;

    public boolean can(String module, String action) {
        // Super admin bypasses permission checks (authentication still required by SecurityFilterChain).
        if (isSuperAdmin()) {
            return true;
        }
        UserPrincipal principal = currentPrincipal();
        return principal != null
                && principal.getRoleId() != null
                && rolePermissionActionRepository.isAllowed(principal.getRoleId(), module, action);
    }

    public boolean isSuperAdmin() {
        UserPrincipal principal = currentPrincipal();
        return principal != null && RbacCatalog.ROLE_SUPER_ADMIN.equalsIgnoreCase(principal.getRoleName());
    }

    private UserPrincipal currentPrincipal() {
        Authentication authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return null;
        }
        return principal;
    }
}
