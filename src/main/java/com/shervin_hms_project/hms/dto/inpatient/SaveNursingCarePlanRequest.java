package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.NursingCarePlanStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SaveNursingCarePlanRequest(
        @NotBlank @Size(max = 255) String careNeed,
        @Size(max = 4000) String goal,
        @NotBlank @Size(max = 4000) String intervention,
        @Size(max = 100) String frequency,
        @Size(max = 150) String assignedTo,
        @NotNull LocalDate startDate,
        LocalDate reviewDate,
        NursingCarePlanStatus status
) {
}
