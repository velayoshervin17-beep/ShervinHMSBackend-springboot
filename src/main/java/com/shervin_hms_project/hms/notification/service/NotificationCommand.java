package com.shervin_hms_project.hms.notification.service;

import lombok.Builder;

/**
 * Internal command used by trusted business services/listeners to create notifications.
 * Not exposed via API.
 */
@Builder
public record NotificationCommand(
        String type,
        String title,
        String message,
        String referenceType,
        Long referenceId,
        Long triggeredByUserId,
        boolean includeTriggeringUser
) {
}
