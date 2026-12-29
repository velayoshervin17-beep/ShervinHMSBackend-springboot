package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.util.PersonNames;

import java.time.LocalDate;

/** The patient details an admission list needs. */
public record PatientSummary(Long id, String patientNo, String fullName, LocalDate dateOfBirth, Sex sex) {

    public static PatientSummary of(Patient patient) {
        return new PatientSummary(patient.getId(), patient.getPatientNo(), PersonNames.of(patient),
                patient.getDateOfBirth(), patient.getSex());
    }
}
