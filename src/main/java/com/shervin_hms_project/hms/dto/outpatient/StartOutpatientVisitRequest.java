package com.shervin_hms_project.hms.dto.outpatient;

import jakarta.validation.constraints.NotNull;

public record StartOutpatientVisitRequest(
        @NotNull Long appointmentId
) {
}
