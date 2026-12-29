package com.shervin_hms_project.hms.notification.event;

import java.time.LocalDateTime;

/** Published when an appointment is moved. A doctor's user ID is null when that doctor has no active login. */
public record AppointmentRescheduledEvent(
        Long appointmentId,
        String appointmentNo,
        LocalDateTime previousVisit,
        LocalDateTime newVisit,
        boolean doctorChanged,
        Long previousDoctorUserId,
        Long newDoctorUserId,
        Long triggeredByUserId
) {
}
