package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateNurseProfileRequest(
        @NotBlank @Size(max = 80) String licenseNo
) {
}
