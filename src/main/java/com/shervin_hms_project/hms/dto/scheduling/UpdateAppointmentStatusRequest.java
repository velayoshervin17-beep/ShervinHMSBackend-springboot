package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.CancellationReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The reason is required for CANCELLED, and the note when the reason is OTHER. Both are only for CANCELLED. */
public record UpdateAppointmentStatusRequest(
        @NotNull AppointmentStatus status,
        CancellationReason cancellationReason,
        @Size(max = 500) String cancellationNote
) {
}
