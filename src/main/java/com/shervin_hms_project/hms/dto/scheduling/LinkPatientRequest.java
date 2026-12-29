package com.shervin_hms_project.hms.dto.scheduling;

import jakarta.validation.constraints.NotNull;

public record LinkPatientRequest(@NotNull Long patientId) {
}
