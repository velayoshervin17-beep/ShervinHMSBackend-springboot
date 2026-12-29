package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.PatientAlertCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportPatientAlertRequest(
        @NotNull PatientAlertCategory category,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 4000) String symptoms,
        @Size(max = 255) String vitals,
        @Size(max = 4000) String actionsTaken,
        @Size(max = 4000) String notes,
        boolean urgent
) {
}
