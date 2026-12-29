package com.shervin_hms_project.hms.dto.ward;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** roomId is used when the bed is created. A bed stays in its room. */
public record SaveBedRequest(
        @NotNull Long roomId,
        @NotBlank @Size(max = 20) String number
) {
}
