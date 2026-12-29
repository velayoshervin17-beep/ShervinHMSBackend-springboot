package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientStatus;
import com.shervin_hms_project.hms.enums.Sex;

import java.time.LocalDate;

public record PatientResponse(
        Long id,
        String patientNo,
        String firstName,
        String lastName,
        String middleName,
        String middleInitial,
        String suffix,
        String fullName,
        LocalDate dateOfBirth,
        Sex sex,
        String phone,
        String address,
        String emergencyContact,
        String emergencyContactPhone,
        String bloodType,
        PatientStatus status,
        LocalDate registeredOn
) {
}
