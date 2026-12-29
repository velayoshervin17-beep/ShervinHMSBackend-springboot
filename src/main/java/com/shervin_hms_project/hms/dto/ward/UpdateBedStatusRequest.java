package com.shervin_hms_project.hms.dto.ward;

import com.shervin_hms_project.hms.enums.BedStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateBedStatusRequest(@NotNull BedStatus status) {
}
