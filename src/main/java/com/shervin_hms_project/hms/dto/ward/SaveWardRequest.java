package com.shervin_hms_project.hms.dto.ward;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveWardRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 30) String floor,
        @Size(max = 50) String type,
        Boolean active
) {
}
