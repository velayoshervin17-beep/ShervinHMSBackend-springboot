package com.shervin_hms_project.hms.notification.event;

/** Published when leave is approved or declined. staffUserId is null when the person has no active login. */
public record LeaveDecidedEvent(Long absenceId, String days, boolean approved, Long staffUserId, Long triggeredByUserId) {
}
