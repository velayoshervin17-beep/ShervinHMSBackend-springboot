package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.NursingTaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record CreateNursingTaskRequest(
        @NotBlank @Size(max = 500) String task,
        @NotNull LocalDateTime dueAt,
        @NotBlank @Size(max = 100) String frequency,
        LocalDate endsOn,
        NursingTaskPriority priority,
        @Size(max = 4000) String notes
) {
}
