package com.shervin_hms_project.hms.dto.admission;

import java.time.LocalDateTime;

public record BedAssignmentResponse(
        Long id,
        BedLocation location,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        String reason,
        String assignedBy
) {
}
