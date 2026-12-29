package com.shervin_hms_project.hms.dto.outpatient;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddOutpatientPrescriptionRequest(
        @NotBlank @Size(max = 150) String medicationName,
        @NotBlank @Size(max = 60) String dose,
        @Size(max = 30) String unit,
        @Size(max = 60) String route,
        @NotBlank @Size(max = 100) String frequency,
        @Size(max = 100) String duration,
        @Size(max = 4000) String instructions
) {
}
