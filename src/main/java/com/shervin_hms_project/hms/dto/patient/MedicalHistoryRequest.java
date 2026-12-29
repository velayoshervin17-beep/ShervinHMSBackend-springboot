package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.MedicalHistoryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MedicalHistoryRequest(
        @NotNull MedicalHistoryType type,
        @NotBlank @Size(max = 255) String condition,
        @Size(max = 30) String since,
        @Size(max = 4000) String notes
) {
}
