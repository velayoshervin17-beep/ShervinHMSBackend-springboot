package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.CareActivityStatus;

import java.time.LocalDateTime;

public record CareActivityResponse(
        Long id,
        Long admissionId,
        LocalDateTime performedAt,
        String activity,
        String notes,
        CareActivityStatus status,
        Long performedByUserId,
        String performedBy
) {
}
