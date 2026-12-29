package com.shervin_hms_project.hms.dto.auth;

/** A newly created account. It holds no token: the new user signs in with their own password. */
public record UserAccountResponse(
        Long userId,
        String email,
        Long employeeId,
        boolean active,
        RoleDto role
) {
}
