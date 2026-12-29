package com.shervin_hms_project.hms.dto.inpatient;

import java.time.LocalDateTime;

/** nurse did the task, or was going to. recordedBy entered it. */
public record NursingTaskRecordResponse(
        Long id,
        LocalDateTime dueAt,
        boolean done,
        String notes,
        LocalDateTime performedAt,
        LocalDateTime recordedAt,
        String nurse,
        String recordedBy
) {
}
