package com.shervin_hms_project.hms.notification.event;

/**
 * Published after a user account is successfully registered.
 * Contains only data needed to build the notification.
 */
public record UserRegisteredEvent(
        Long userId,
        String email,
        String roleName,
        Long triggeredByUserId
) {
}
