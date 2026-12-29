package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientFlagType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PatientFlagRequest(
        @NotNull PatientFlagType type,
        @NotBlank @Size(max = 160) String label,
        Boolean active
) {
}
