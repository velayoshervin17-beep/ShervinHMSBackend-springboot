package com.shervin_hms_project.hms.notification.service.impl;

import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.notification.dto.MarkAllReadResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationPageResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationResponse;
import com.shervin_hms_project.hms.notification.dto.UnreadCountResponse;
import com.shervin_hms_project.hms.notification.entity.Notification;
import com.shervin_hms_project.hms.notification.entity.NotificationRecipient;
import com.shervin_hms_project.hms.notification.enums.NotificationScope;
import com.shervin_hms_project.hms.notification.repository.NotificationRecipientRepository;
import com.shervin_hms_project.hms.notification.repository.NotificationRepository;
import com.shervin_hms_project.hms.notification.service.NotificationCommand;
import com.shervin_hms_project.hms.notification.service.NotificationService;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;
    private final NotificationRecipientRepository notificationRecipientRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    @Override
    @Transactional
    public void notifyUser(Long userId, NotificationCommand command) {
        require(command, "command");
        Long targetUserId = requireId(userId, "userId");
        userRepository.findByIdAndIsActiveTrue(targetUserId)
                .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST, "Recipient user not found or inactive"));

        createNotification(NotificationScope.USER, List.of(targetUserId), command);
    }

    @Override
    @Transactional
    public void notifyUsers(Collection<Long> userIds, NotificationCommand command) {
        require(command, "command");
        if (userIds == null || userIds.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "userIds are required");
        }

        Set<Long> requestedIds = dedupeIds(userIds);
        List<User> activeUsers = userRepository.findAllById(requestedIds).stream()
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .toList();

        Set<Long> activeIds = activeUsers.stream().map(User::getId).collect(java.util.stream.Collectors.toSet());
        List<Long> missingOrInactive = requestedIds.stream().filter(id -> !activeIds.contains(id)).toList();
        if (!missingOrInactive.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Recipient users not found or inactive: " + missingOrInactive);
        }

        createNotification(NotificationScope.USERS, activeUsers.stream().map(User::getId).toList(), command);
    }

    @Override
    @Transactional
    public void notifyRole(String roleName, NotificationCommand command) {
        require(command, "command");
        String normalizedRoleName = requireText(roleName, "roleName", 100);
        roleRepository.findByName(normalizedRoleName)
                .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST, "Role not found: " + normalizedRoleName));

        List<Long> recipientIds = userRepository.findByRole_NameIgnoreCaseAndIsActiveTrue(normalizedRoleName).stream()
                .map(User::getId)
                .toList();

        createNotification(NotificationScope.ROLE, recipientIds, command);
    }

    @Override
    @Transactional
    public void notifyAll(NotificationCommand command) {
        require(command, "command");
        List<Long> recipientIds = userRepository.findByIsActiveTrue().stream()
                .map(User::getId)
                .toList();
        createNotification(NotificationScope.GLOBAL, recipientIds, command);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPageResponse getMyNotifications(Long currentUserId, Pageable pageable) {
        Long userId = requireCurrentUserId(currentUserId);
        Pageable safePageable = sanitizePageable(pageable);
        Page<NotificationResponse> page = notificationRecipientRepository.findInbox(userId, safePageable);

        return NotificationPageResponse.builder()
                .items(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse getMyUnreadCount(Long currentUserId) {
        Long userId = requireCurrentUserId(currentUserId);
        return UnreadCountResponse.builder()
                .unreadCount(notificationRecipientRepository.countByUserIdAndIsReadFalse(userId))
                .build();
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long currentUserId, Long notificationId) {
        Long userId = requireCurrentUserId(currentUserId);
        Long targetNotificationId = requireId(notificationId, "notificationId");

        NotificationRecipient recipient = notificationRecipientRepository
                .findByNotificationIdAndUserId(targetNotificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Notification not found"));

        if (!Boolean.TRUE.equals(recipient.getIsRead())) {
            recipient.setIsRead(true);
            recipient.setReadAt(LocalDateTime.now());
            notificationRecipientRepository.save(recipient);
        }

        Notification notification = recipient.getNotification();
        return NotificationResponse.builder()
                .id(notification.getId())
                .type(notification.getType())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .referenceType(notification.getReferenceType())
                .referenceId(notification.getReferenceId())
                .isRead(true)
                .readAt(recipient.getReadAt())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public MarkAllReadResponse markAllAsRead(Long currentUserId) {
        Long userId = requireCurrentUserId(currentUserId);
        int updated = notificationRecipientRepository.markAllRead(userId, LocalDateTime.now());
        return MarkAllReadResponse.builder()
                .updated(updated)
                .unreadCount(notificationRecipientRepository.countByUserIdAndIsReadFalse(userId))
                .build();
    }

    private void createNotification(NotificationScope scope, Collection<Long> candidateRecipientIds, NotificationCommand command) {
        validateCommand(command);
        // Nobody holds the role yet: the business action must still succeed.
        if (candidateRecipientIds.isEmpty()) {
            log.info("Skipping notification {} (scope={}) because it has no recipients", command.type(), scope);
            return;
        }
        Set<Long> recipients = dedupeIds(candidateRecipientIds);
        if (!command.includeTriggeringUser() && command.triggeredByUserId() != null) {
            recipients.remove(command.triggeredByUserId());
        }

        if (recipients.isEmpty()) {
            log.info("Skipping notification {} (scope={}) because there are no eligible recipients", command.type(), scope);
            return;
        }

        Notification notification = Notification.builder()
                .type(command.type().trim())
                .title(command.title().trim())
                .message(command.message().trim())
                .referenceType(trimToNull(command.referenceType()))
                .referenceId(command.referenceId())
                .scope(scope)
                .createdBy(command.triggeredByUserId())
                .createdAt(LocalDateTime.now())
                .build();

        for (Long recipientUserId : recipients) {
            notification.getRecipients().add(NotificationRecipient.builder()
                    .notification(notification)
                    .userId(recipientUserId)
                    .isRead(false)
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        notificationRepository.save(notification);
        log.info("Created notification type={} scope={} recipients={}", notification.getType(), scope, recipients.size());
    }

    private void validateCommand(NotificationCommand command) {
        if (command == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Notification command is required");
        }
        requireText(command.type(), "type", 100);
        requireText(command.title(), "title", 255);
        requireText(command.message(), "message", 4000);
        if (command.referenceType() != null && command.referenceType().trim().length() > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "referenceType is too long");
        }
    }

    private <T> T require(T value, String field) {
        if (value == null) {
            throw new ResponseStatusException(BAD_REQUEST, field + " is required");
        }
        return value;
    }

    private Pageable sanitizePageable(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, DEFAULT_PAGE_SIZE);
        }
        int page = Math.max(pageable.getPageNumber(), 0);
        int size = pageable.getPageSize() <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageable.getPageSize(), MAX_PAGE_SIZE);
        // Query defines canonical ordering (newest first).
        return PageRequest.of(page, size);
    }

    private Long requireCurrentUserId(Long currentUserId) {
        return requireId(currentUserId, "authenticated user");
    }

    private Long requireId(Long id, String field) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "A valid " + field + " is required");
        }
        return id;
    }

    private String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, field + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ResponseStatusException(BAD_REQUEST, field + " is too long");
        }
        return trimmed;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Set<Long> dedupeIds(Collection<Long> ids) {
        LinkedHashSet<Long> result = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            if (id <= 0) {
                throw new ResponseStatusException(BAD_REQUEST, "Recipient user id must be positive");
            }
            result.add(id);
        }
        if (result.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "At least one recipient user id is required");
        }
        return result;
    }

    @SuppressWarnings("unused")
    private void ensureNoDuplicateRecipientRows(Notification notification) {
        // Defensive guard; DB unique constraint (notification_id, user_id) is the final authority.
        long distinct = notification.getRecipients().stream()
                .map(NotificationRecipient::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        if (distinct != notification.getRecipients().size()) {
            throw new ResponseStatusException(BAD_REQUEST, "Duplicate notification recipients are not allowed");
        }
    }
}
