package com.shervin_hms_project.hms.notification.event;

import java.util.Set;

/** Published when a patient is admitted. doctorUserIds are the logins of the doctor who asked for it and of the attending doctor. */
public record PatientAdmittedEvent(
        Long admissionId,
        String admissionNo,
        String bed,
        Set<Long> doctorUserIds,
        Long triggeredByUserId
) {
}
