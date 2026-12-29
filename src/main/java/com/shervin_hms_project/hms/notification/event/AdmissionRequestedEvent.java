package com.shervin_hms_project.hms.notification.event;

/** Published when a doctor sends an admission request. */
public record AdmissionRequestedEvent(
        Long admissionRequestId,
        String priority,
        Long triggeredByUserId
) {
}
