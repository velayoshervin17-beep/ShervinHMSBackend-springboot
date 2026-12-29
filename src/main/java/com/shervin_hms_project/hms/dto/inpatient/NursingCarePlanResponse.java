package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.NursingCarePlanStatus;

import java.time.LocalDate;

public record NursingCarePlanResponse(
        Long id,
        Long admissionId,
        String careNeed,
        String goal,
        String intervention,
        String frequency,
        String assignedTo,
        LocalDate startDate,
        LocalDate reviewDate,
        NursingCarePlanStatus status
) {
}
