package com.shervin_hms_project.hms.notification.event;

/** Published when the leave of a doctor falls on booked appointments. */
public record DoctorAwayEvent(Long absenceId, String doctor, int appointments, Long triggeredByUserId) {
}
