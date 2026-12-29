package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientFlagType;

public record PatientFlagResponse(
        Long id,
        Long patientId,
        Long allergyId,
        PatientFlagType type,
        String label,
        boolean active
) {
}
