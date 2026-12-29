package com.shervin_hms_project.hms.notification.event;

/** doctorUserId is null when the doctor has no active login. */
public record AdmissionRequestRejectedEvent(
        Long admissionRequestId,
        Long doctorUserId,
        Long triggeredByUserId
) {
}
