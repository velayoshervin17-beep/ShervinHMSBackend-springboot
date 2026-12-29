package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentSource;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Every filter is optional. q searches the reference number, and the name, number and phone of the patient or guest.
 * date is one day, from and to are a range. unlinked: only guests without a patient record.
 * toMove: only booked appointments, from today, on a day the doctor is away.
 */
public record AppointmentFilter(
        String q,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        List<AppointmentStatus> status,
        Long doctorId,
        Long patientId,
        String department,
        AppointmentSource source,
        Boolean unlinked,
        Boolean toMove
) {
}
