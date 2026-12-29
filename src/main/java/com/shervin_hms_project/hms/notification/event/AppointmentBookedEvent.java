package com.shervin_hms_project.hms.notification.event;

import java.time.LocalDate;
import java.time.LocalTime;

/** Published when an appointment is booked. doctorUserId is null when the doctor has no active login, triggeredByUserId when a guest booked. */
public record AppointmentBookedEvent(
        Long appointmentId,
        String appointmentNo,
        LocalDate date,
        LocalTime time,
        Long doctorUserId,
        Long triggeredByUserId,
        boolean bookedByGuest
) {
}
