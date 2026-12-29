package com.shervin_hms_project.hms.notification.event;

/** Published when a nurse is away on shifts in which they have patients. patientShifts counts each patient once per shift. */
public record NurseAwayEvent(Long absenceId, String nurse, String days, int patientShifts, Long triggeredByUserId) {
}
