package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentStatus;

import java.time.LocalDate;

/** How many appointments one department has on one day with one status. */
public record AppointmentCount(LocalDate date, String department, AppointmentStatus status, long count) {
}
