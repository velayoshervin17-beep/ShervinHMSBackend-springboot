package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.TreatmentPlanStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** doctorProfileId is only needed when the logged-in user is not a doctor. */
public record SaveTreatmentPlanRequest(
        Long doctorProfileId,
        @NotBlank @Size(max = 4000) String diagnosis,
        @Size(max = 4000) String goals,
        @Size(max = 4000) String instructions,
        @Size(max = 100) String expectedDuration,
        LocalDate reviewDate,
        @Size(max = 500) String changeNote,
        TreatmentPlanStatus status
) {
}
