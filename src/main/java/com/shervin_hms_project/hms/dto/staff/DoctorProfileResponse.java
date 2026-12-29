package com.shervin_hms_project.hms.dto.staff;

public record DoctorProfileResponse(
        Long id,
        Long employeeId,
        String specialty,
        String licenseNo,
        String prcNo,
        String room,
        boolean active
) {
}
