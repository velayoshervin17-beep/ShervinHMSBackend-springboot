package com.shervin_hms_project.hms.notification.controller;

import com.shervin_hms_project.hms.notification.dto.MarkAllReadResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationPageResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationResponse;
import com.shervin_hms_project.hms.notification.dto.UnreadCountResponse;
import com.shervin_hms_project.hms.notification.service.NotificationService;
import com.shervin_hms_project.hms.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public NotificationPageResponse getMyNotifications(
            @PageableDefault(size = 20) Pageable pageable) {
        return notificationService.getMyNotifications(currentUserId(), pageable);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount() {
        return notificationService.getMyUnreadCount(currentUserId());
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markAsRead(@PathVariable Long id) {
        return notificationService.markAsRead(currentUserId(), id);
    }

    @PatchMapping("/read-all")
    public MarkAllReadResponse markAllAsRead() {
        return notificationService.markAllAsRead(currentUserId());
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserPrincipal principal
                && principal.getId() != null) {
            return principal.getId();
        }
        throw new ResponseStatusException(UNAUTHORIZED, "Authentication is required");
    }
}
