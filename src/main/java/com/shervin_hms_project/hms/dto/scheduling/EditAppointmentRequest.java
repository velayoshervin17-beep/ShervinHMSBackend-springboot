package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What staff may correct before the patient is checked in. The doctor, date and time change by rescheduling. */
public record EditAppointmentRequest(
        @NotNull AppointmentType type,
        @Size(max = 1000) String reason,
        @Size(max = 1000) String additionalNotes
) {
}
