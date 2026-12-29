package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.AllergySeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PatientAllergyRequest(
        @NotBlank @Size(max = 150) String allergen,
        @Size(max = 255) String reaction,
        @NotNull AllergySeverity severity,
        Boolean active
) {
}
