package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.RescheduleReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/** The doctor may be another one of the same department. The note is required when the reason is OTHER. */
public record RescheduleAppointmentRequest(
        @NotNull Long doctorProfileId,
        @NotNull LocalDate date,
        @NotNull LocalTime time,
        @NotNull RescheduleReason reason,
        @Size(max = 500) String note
) {
}
