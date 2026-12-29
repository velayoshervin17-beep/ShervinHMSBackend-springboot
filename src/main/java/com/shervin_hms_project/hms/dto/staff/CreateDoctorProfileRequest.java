package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateDoctorProfileRequest(
        @NotBlank @Size(max = 150) String specialty,
        @NotBlank @Size(max = 80) String licenseNo,
        @Size(max = 80) String prcNo,
        @Size(max = 50) String room
) {
}
