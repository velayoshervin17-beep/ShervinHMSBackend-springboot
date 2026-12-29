package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.MedicationOrderStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateMedicationOrderStatusRequest(
        @NotNull MedicationOrderStatus status
) {
}
