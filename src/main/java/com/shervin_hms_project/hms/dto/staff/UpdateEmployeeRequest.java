package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * The whole employee record in one save. The employee number is generated and the email belongs to the user account,
 * so neither is here. departmentId, employmentStatus and roleId stay as they are when null.
 * doctor is used only when the role is DOCTOR, and nurse only when it is NURSE.
 */
public record UpdateEmployeeRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Size(max = 100) String middleName,
        @Size(max = 30) String suffix,
        @Size(max = 30) String phone,
        @Size(max = 100) String positionTitle,
        Long departmentId,
        LocalDate hiredAt,
        @Size(max = 30) String employmentStatus,
        Long roleId,
        @Valid Doctor doctor,
        @Valid Nurse nurse
) {

    public record Doctor(
            @NotBlank @Size(max = 150) String specialty,
            @NotBlank @Size(max = 80) String licenseNo,
            @Size(max = 80) String prcNo,
            @Size(max = 50) String room
    ) {
    }

    public record Nurse(@NotBlank @Size(max = 80) String licenseNo) {
    }
}
