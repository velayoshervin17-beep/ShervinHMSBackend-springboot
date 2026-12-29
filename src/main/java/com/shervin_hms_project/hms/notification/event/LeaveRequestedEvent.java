package com.shervin_hms_project.hms.notification.event;

import java.util.List;

/** Published when a nurse or doctor asks for leave, or a supervisor asks for them. */
public record LeaveRequestedEvent(Long absenceId, String name, String days, List<Long> approverUserIds, Long triggeredByUserId) {
}
