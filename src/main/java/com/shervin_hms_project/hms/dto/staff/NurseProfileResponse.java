package com.shervin_hms_project.hms.dto.staff;

public record NurseProfileResponse(
        Long id,
        Long employeeId,
        String licenseNo,
        boolean active
) {
}
