package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.MedicationAdministrationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record RecordMedicationAdministrationRequest(
        @NotNull LocalDate doseDate,
        @NotNull LocalTime scheduledTime,
        @NotNull MedicationAdministrationStatus status,
        @NotNull LocalDateTime administeredAt,
        @Size(max = 4000) String notes
) {
}
