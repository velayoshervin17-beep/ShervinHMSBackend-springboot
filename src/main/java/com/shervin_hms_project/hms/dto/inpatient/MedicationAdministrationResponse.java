package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.MedicationAdministrationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record MedicationAdministrationResponse(
        Long id,
        Long medicationOrderId,
        String medication,
        LocalDate doseDate,
        LocalTime scheduledTime,
        MedicationAdministrationStatus status,
        LocalDateTime administeredAt,
        String notes,
        Long administeredByUserId,
        String administeredBy
) {
}
