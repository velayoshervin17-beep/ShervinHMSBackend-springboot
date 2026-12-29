package com.shervin_hms_project.hms.notification.event;

/** Published when a nurse is asked to cover a shift, or no longer has to. nurseUserId is null when the nurse has no active login. */
public record NurseCoverChangedEvent(Long coverId, int patients, String shift, boolean ended, Long nurseUserId, Long triggeredByUserId) {
}
