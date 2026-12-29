package com.shervin_hms_project.hms.dto.staff;

import java.time.LocalDate;

/** The days a doctor cannot be booked, without the reason. */
public record DoctorAbsence(Long doctorProfileId, LocalDate firstDay, LocalDate lastDay) {
}
