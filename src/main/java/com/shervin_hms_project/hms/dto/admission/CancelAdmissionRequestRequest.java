package com.shervin_hms_project.hms.dto.admission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelAdmissionRequestRequest(@NotBlank @Size(max = 500) String reason) {
}
