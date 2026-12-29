package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.ClinicalRecordType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClinicalRecordRequest(
        @NotNull Long admissionId,
        @NotNull ClinicalRecordType type,
        @NotBlank @Size(max = 4000) String note
) {
}
