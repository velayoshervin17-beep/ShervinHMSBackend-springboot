package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.MedicationOrderStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record MedicationOrderResponse(
        Long id,
        Long admissionId,
        String medicationName,
        String dose,
        String unit,
        String route,
        String frequency,
        List<LocalTime> times,
        LocalDate startDate,
        LocalDate endDate,
        String instructions,
        Long prescribingDoctorId,
        String prescribingDoctor,
        MedicationOrderStatus status,
        LocalDateTime createdAt
) {
}
