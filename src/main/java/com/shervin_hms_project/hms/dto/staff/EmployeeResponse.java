package com.shervin_hms_project.hms.dto.staff;

import java.time.LocalDate;

public record EmployeeResponse(
        Long id,
        String employeeNo,
        String firstName,
        String lastName,
        String middleName,
        String middleInitial,
        String suffix,
        String email,
        String phone,
        String positionTitle,
        Long departmentId,
        String department,
        LocalDate hiredAt,
        String employmentStatus,
        Long roleId,
        String roleName,
        String displayName,
        DoctorProfileResponse doctor,
        NurseProfileResponse nurse,
        String photoUrl
) {
}
