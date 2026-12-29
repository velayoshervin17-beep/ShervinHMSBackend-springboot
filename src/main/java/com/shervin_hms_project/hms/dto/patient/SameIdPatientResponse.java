package com.shervin_hms_project.hms.dto.patient;

import java.time.LocalDate;

/** Another patient with the same ID, who may be the same person registered twice. */
public record SameIdPatientResponse(Long patientId, String patientNo, String fullName, LocalDate dateOfBirth) {
}
