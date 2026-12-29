package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientStatus;
import com.shervin_hms_project.hms.enums.Sex;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdatePatientRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Size(max = 100) String middleName,
        @Size(max = 10) String middleInitial,
        @Size(max = 30) String suffix,
        @NotNull @PastOrPresent LocalDate dateOfBirth,
        @NotNull Sex sex,
        @NotBlank @Size(max = 30) String phone,
        @Size(max = 255) String address,
        @Size(max = 255) String emergencyContact,
        @Size(max = 30) String emergencyContactPhone,
        @Size(max = 10) String bloodType,
        @NotNull PatientStatus status
) {
}
