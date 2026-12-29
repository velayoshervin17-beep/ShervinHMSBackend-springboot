package com.shervin_hms_project.hms.controller.admin;

import com.shervin_hms_project.hms.dto.admin.CreateUserRequest;
import com.shervin_hms_project.hms.dto.admin.RoleOption;
import com.shervin_hms_project.hms.dto.admin.UpdateUserStatusRequest;
import com.shervin_hms_project.hms.dto.admin.UserResponse;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.service.admin.UserAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserAccountController {

    private final UserAccountService userAccountService;

    @GetMapping
    @PreAuthorize("@rbac.can('USER_ACCOUNTS', 'VIEW')")
    public PageResponse<UserResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return userAccountService.search(q, roleId, active, page, size);
    }

    /** Role names for filters and forms. Permissions need the Roles & Permissions module. */
    @GetMapping("/role-options")
    @PreAuthorize("@rbac.can('USER_ACCOUNTS', 'VIEW') or @rbac.can('EMPLOYEES', 'VIEW')")
    public List<RoleOption> getRoleOptions() {
        return userAccountService.getRoleOptions();
    }

    @GetMapping("/{userId}")
    @PreAuthorize("@rbac.can('USER_ACCOUNTS', 'VIEW')")
    public UserResponse get(@PathVariable Long userId) {
        return userAccountService.get(userId);
    }

    /** Only a super admin creates user accounts. The User Accounts permission is not enough. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@rbac.isSuperAdmin()")
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return userAccountService.create(request);
    }

    /** Sets the password back to the default one. */
    @PostMapping("/{userId}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@rbac.can('USER_ACCOUNTS', 'MANAGE')")
    public void resetPassword(@PathVariable Long userId) {
        userAccountService.resetPassword(userId);
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("@rbac.can('USER_ACCOUNTS', 'MANAGE')")
    public UserResponse changeStatus(@PathVariable Long userId, @Valid @RequestBody UpdateUserStatusRequest request) {
        return userAccountService.changeStatus(userId, request.active());
    }
}
