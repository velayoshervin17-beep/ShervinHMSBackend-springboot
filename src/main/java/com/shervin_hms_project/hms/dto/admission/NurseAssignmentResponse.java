package com.shervin_hms_project.hms.dto.admission;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record NurseAssignmentResponse(
        Long id,
        Long nurseProfileId,
        Long admissionId,
        Long assignedByUserId,
        String shift,
        LocalDateTime assignedAt,
        LocalDateTime endedAt,
        boolean active,
        String nurse,
        String assignedBy,
        LocalDate startsOn
) {
}
