package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.TreatmentPlanItemCategory;
import com.shervin_hms_project.hms.enums.TreatmentPlanItemStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record SaveTreatmentPlanItemRequest(
        @NotNull TreatmentPlanItemCategory category,
        @NotBlank @Size(max = 500) String description,
        @Size(max = 4000) String instructions,
        @Size(max = 100) String frequency,
        @NotNull LocalDate startDate,
        LocalTime startTime,
        LocalDate endDate,
        @Size(max = 150) String responsible,
        TreatmentPlanItemStatus status
) {
}
