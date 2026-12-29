package com.shervin_hms_project.hms.dto.admission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransferAdmissionRequest(
        @NotNull Long bedId,
        @NotBlank @Size(max = 1000) String reason
) {
}
