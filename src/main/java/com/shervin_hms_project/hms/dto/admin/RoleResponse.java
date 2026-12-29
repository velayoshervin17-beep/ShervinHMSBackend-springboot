package com.shervin_hms_project.hms.dto.admin;

import com.shervin_hms_project.hms.dto.auth.PermissionDto;

import java.util.List;

public record RoleResponse(Long id, String name, String description, long users, List<PermissionDto> permissions) {
}
