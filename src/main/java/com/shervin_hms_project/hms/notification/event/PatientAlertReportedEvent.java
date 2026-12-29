package com.shervin_hms_project.hms.notification.event;

/** Published after a patient concern is reported. doctorUserId is null when the doctor has no active login. */
public record PatientAlertReportedEvent(
        Long alertId,
        String admissionNo,
        String category,
        boolean urgent,
        Long doctorUserId,
        Long triggeredByUserId
) {
}
