package com.shervin_hms_project.hms.dto.inpatient;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * dueAt is the time shown to the nurse, so the same time cannot be recorded twice. performedAt is needed when done.
 * nurseProfileId is the nurse who did it, or who was going to, when that is not the signed-in user. byMe says that the
 * signed-in user did it. One of them is needed when the patient is not assigned to the signed-in user.
 */
public record RecordNursingTaskRequest(
        @NotNull LocalDateTime dueAt,
        @NotNull Boolean done,
        LocalDateTime performedAt,
        @Size(max = 4000) String notes,
        Long nurseProfileId,
        Boolean byMe
) {
}
