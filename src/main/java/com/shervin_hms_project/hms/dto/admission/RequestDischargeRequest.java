package com.shervin_hms_project.hms.dto.admission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Written by the doctor. doctorProfileId is only needed when the logged-in user is not a doctor. */
public record RequestDischargeRequest(
        Long doctorProfileId,
        @NotBlank @Size(max = 4000) String diagnosis,
        @NotBlank @Size(max = 4000) String instructions,
        @Size(max = 4000) String followUp,
        @Size(max = 4000) String medicationInstructions,
        @NotNull LocalDate dischargeDate
) {
}
