package com.shervin_hms_project.hms.dto.inpatient;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCareActivityRequest(
        @NotBlank @Size(max = 400) String activity,
        @Size(max = 4000) String notes
) {
}
