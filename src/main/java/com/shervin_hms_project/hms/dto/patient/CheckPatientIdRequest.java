package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientIdType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** patientId is the patient the ID is for, or null while they are being registered. */
public record CheckPatientIdRequest(@NotNull PatientIdType type, @NotBlank @Size(max = 60) String number, Long patientId) {
}
