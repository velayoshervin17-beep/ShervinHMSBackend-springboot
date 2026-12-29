package com.shervin_hms_project.hms.notification.event;

/** Published when a nurse is assigned to an admission. nurseUserId is null when the nurse has no active login. */
public record NurseAssignedEvent(
        Long admissionId,
        String admissionNo,
        Long nurseUserId,
        Long triggeredByUserId
) {
}
