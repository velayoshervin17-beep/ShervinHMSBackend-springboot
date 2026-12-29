package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateEmployeeRequest(
        /** Generated when blank. */
        @Size(max = 50) String employeeNo,
        @NotBlank String firstName,
        @NotBlank String lastName,
        String middleName,
        String middleInitial,
        String suffix,
        @Email String email,
        String phone,
        String positionTitle,
        Long departmentId,
        LocalDate hiredAt,
        @NotBlank String employmentStatus,
        @NotNull Long roleId
) {
}
