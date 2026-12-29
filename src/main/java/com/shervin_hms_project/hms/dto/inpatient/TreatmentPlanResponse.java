package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.TreatmentPlanStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record TreatmentPlanResponse(
        Long id,
        Long admissionId,
        Integer version,
        String diagnosis,
        String goals,
        String instructions,
        String expectedDuration,
        LocalDate reviewDate,
        String changeNote,
        TreatmentPlanStatus status,
        Long doctorProfileId,
        String doctorName,
        LocalDateTime createdAt
) {
}
