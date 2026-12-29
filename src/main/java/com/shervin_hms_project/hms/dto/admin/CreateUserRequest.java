package com.shervin_hms_project.hms.dto.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The account starts with the default password and without a role. The role is chosen under Employees. */
public record CreateUserRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Size(max = 100) String middleName,
        @Size(max = 30) String suffix,
        @NotBlank @Email @Size(max = 150) String email
) {
}
