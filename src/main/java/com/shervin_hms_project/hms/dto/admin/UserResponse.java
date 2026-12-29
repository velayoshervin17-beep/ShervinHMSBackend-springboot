package com.shervin_hms_project.hms.dto.admin;

import java.time.LocalDateTime;

/** A sign-in account. Staff details and the role are kept under Employees. */
public record UserResponse(
        Long id,
        String email,
        String displayName,
        Long roleId,
        String role,
        boolean active,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        String photoUrl
) {
}
