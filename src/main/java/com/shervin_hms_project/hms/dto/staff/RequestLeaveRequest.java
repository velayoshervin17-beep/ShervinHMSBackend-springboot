package com.shervin_hms_project.hms.dto.staff;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** A nurse or doctor asking for their own leave. */
public record RequestLeaveRequest(@NotNull LocalDate firstDay, @NotNull LocalDate lastDay, @Size(max = 500) String note) {
}
