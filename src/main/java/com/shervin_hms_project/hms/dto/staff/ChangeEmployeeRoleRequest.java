package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.constraints.NotNull;

public record ChangeEmployeeRoleRequest(@NotNull Long roleId) {
}
