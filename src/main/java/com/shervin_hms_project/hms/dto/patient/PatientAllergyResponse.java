package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.AllergySeverity;

public record PatientAllergyResponse(
        Long id,
        Long patientId,
        String allergen,
        String reaction,
        AllergySeverity severity,
        boolean active
) {
}
