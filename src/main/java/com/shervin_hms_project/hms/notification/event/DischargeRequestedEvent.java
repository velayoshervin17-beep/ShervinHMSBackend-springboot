package com.shervin_hms_project.hms.notification.event;

/** Published when a doctor first requests a discharge. */
public record DischargeRequestedEvent(
        Long admissionId,
        String admissionNo,
        Long triggeredByUserId
) {
}
