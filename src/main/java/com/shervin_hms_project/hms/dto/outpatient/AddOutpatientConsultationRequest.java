package com.shervin_hms_project.hms.dto.outpatient;

import com.shervin_hms_project.hms.enums.ClinicalRecordType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddOutpatientConsultationRequest(
        @NotNull ClinicalRecordType type,
        @NotBlank @Size(max = 4000) String diagnosis,
        @Size(max = 4000) String plan,
        @NotBlank @Size(max = 4000) String note
) {
}
