package com.shervin_hms_project.hms.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarkAllReadResponse {
    private long updated;
    private long unreadCount;
}
