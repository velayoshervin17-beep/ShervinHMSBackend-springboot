package com.shervin_hms_project.hms.dto.inpatient;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PatientAlertNoteRequest(
        @NotBlank @Size(max = 4000) String note
) {
}
