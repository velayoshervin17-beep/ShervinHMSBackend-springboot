package com.shervin_hms_project.hms.dto.inpatient;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** doctorProfileId is only needed when the logged-in user is not a doctor. */
public record SaveMedicationOrderRequest(
        Long doctorProfileId,
        @NotBlank @Size(max = 150) String medicationName,
        @NotBlank @Size(max = 50) String dose,
        @NotBlank @Size(max = 30) String unit,
        @NotBlank @Size(max = 50) String route,
        @NotBlank @Size(max = 100) String frequency,
        List<@NotNull LocalTime> times,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @Size(max = 4000) String instructions
) {
}
