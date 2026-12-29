package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeclineLeaveRequest(@NotBlank @Size(max = 500) String reason) {
}
