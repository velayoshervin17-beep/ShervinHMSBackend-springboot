package com.shervin_hms_project.hms.notification.service;

import com.shervin_hms_project.hms.notification.dto.MarkAllReadResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationPageResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationResponse;
import com.shervin_hms_project.hms.notification.dto.UnreadCountResponse;
import org.springframework.data.domain.Pageable;

import java.util.Collection;

public interface NotificationService {

    void notifyUser(Long userId, NotificationCommand command);

    void notifyUsers(Collection<Long> userIds, NotificationCommand command);

    void notifyRole(String roleName, NotificationCommand command);

    void notifyAll(NotificationCommand command);

    NotificationPageResponse getMyNotifications(Long currentUserId, Pageable pageable);

    UnreadCountResponse getMyUnreadCount(Long currentUserId);

    NotificationResponse markAsRead(Long currentUserId, Long notificationId);

    MarkAllReadResponse markAllAsRead(Long currentUserId);
}
