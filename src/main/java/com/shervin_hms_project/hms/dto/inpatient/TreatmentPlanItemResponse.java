package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.TreatmentPlanItemCategory;
import com.shervin_hms_project.hms.enums.TreatmentPlanItemStatus;

import java.time.LocalDate;
import java.time.LocalTime;

public record TreatmentPlanItemResponse(
        Long id,
        Long admissionId,
        TreatmentPlanItemCategory category,
        String description,
        String instructions,
        String frequency,
        LocalDate startDate,
        LocalTime startTime,
        LocalDate endDate,
        String responsible,
        TreatmentPlanItemStatus status,
        boolean nursingTask
) {
}
