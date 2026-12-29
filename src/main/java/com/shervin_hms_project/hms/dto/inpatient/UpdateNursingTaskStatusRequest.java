package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.NursingTaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateNursingTaskStatusRequest(
        @NotNull NursingTaskStatus status,
        @Size(max = 500) String reason
) {
}
