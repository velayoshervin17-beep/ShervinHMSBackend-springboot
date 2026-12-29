package com.shervin_hms_project.hms.notification.service.impl;

import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.notification.dto.MarkAllReadResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationPageResponse;
import com.shervin_hms_project.hms.notification.dto.NotificationResponse;
import com.shervin_hms_project.hms.notification.entity.Notification;
import com.shervin_hms_project.hms.notification.entity.NotificationRecipient;
import com.shervin_hms_project.hms.notification.enums.NotificationScope;
import com.shervin_hms_project.hms.notification.repository.NotificationRecipientRepository;
import com.shervin_hms_project.hms.notification.repository.NotificationRepository;
import com.shervin_hms_project.hms.notification.service.NotificationCommand;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceImplTest {

    private NotificationRepository notificationRepository;
    private NotificationRecipientRepository notificationRecipientRepository;
    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        notificationRecipientRepository = mock(NotificationRecipientRepository.class);
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        service = new NotificationServiceImpl(notificationRepository, notificationRecipientRepository, userRepository, roleRepository);
    }

    @Test
    void notifyUser_createsNotificationForOneActiveUser() {
        when(userRepository.findByIdAndIsActiveTrue(10L)).thenReturn(Optional.of(activeUser(10L, "nurse@hms.local", "NURSE")));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.notifyUser(10L, command("USER_REGISTERED", 99L));

        Notification saved = capturedNotification();
        assertEquals(NotificationScope.USER, saved.getScope());
        assertEquals("USER_REGISTERED", saved.getType());
        assertEquals("USER", saved.getReferenceType());
        assertEquals(99L, saved.getReferenceId());
        assertEquals(Set.of(10L), recipientIds(saved));
    }

    @Test
    void notifyUsers_dedupesAndCreatesRecipients() {
        when(userRepository.findAllById(any())).thenReturn(List.of(activeUser(10L, "a@hms.local", "NURSE"), activeUser(11L, "b@hms.local", "DOCTOR")));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.notifyUsers(List.of(10L, 11L, 10L), command("TEST_EVENT", 1L));

        Notification saved = capturedNotification();
        assertEquals(NotificationScope.USERS, saved.getScope());
        assertEquals(Set.of(10L, 11L), recipientIds(saved));
        assertEquals(2, saved.getRecipients().size());
    }

    @Test
    void notifyUsers_rejectsInactiveRecipient() {
        User inactive = activeUser(10L, "inactive@hms.local", "NURSE");
        inactive.setIsActive(false);
        when(userRepository.findAllById(any())).thenReturn(List.of(inactive));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.notifyUsers(List.of(10L), command("TEST_EVENT", 1L)));

        assertEquals(400, ex.getStatusCode().value());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void notifyRole_notifiesActiveRoleUsersAndExcludesTriggeringUser() {
        when(roleRepository.findByName("SUPER_ADMIN")).thenReturn(Optional.of(Role.builder().id(1L).name("SUPER_ADMIN").build()));
        when(userRepository.findByRole_NameIgnoreCaseAndIsActiveTrue("SUPER_ADMIN"))
                .thenReturn(List.of(activeUser(1L, "admin@hms.local", "SUPER_ADMIN"), activeUser(2L, "admin2@hms.local", "SUPER_ADMIN")));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.notifyRole("SUPER_ADMIN", commandWithTrigger("USER_REGISTERED", 77L, 1L));

        Notification saved = capturedNotification();
        assertEquals(NotificationScope.ROLE, saved.getScope());
        assertEquals(Set.of(2L), recipientIds(saved));
    }

    @Test
    void notifyRole_withNobodyInTheRoleIsSkippedWithoutAnError() {
        when(roleRepository.findByName("ADMISSION")).thenReturn(Optional.of(Role.builder().id(3L).name("ADMISSION").build()));
        when(userRepository.findByRole_NameIgnoreCaseAndIsActiveTrue("ADMISSION")).thenReturn(List.of());

        service.notifyRole("ADMISSION", command("TEST_EVENT", 1L));

        verify(notificationRepository, org.mockito.Mockito.never()).save(any(Notification.class));
    }

    @Test
    void notifyAll_notifiesAllActiveUsers() {
        when(userRepository.findByIsActiveTrue()).thenReturn(List.of(
                activeUser(1L, "a@hms.local", "SUPER_ADMIN"),
                activeUser(2L, "b@hms.local", "NURSE")
        ));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.notifyAll(command("BROADCAST", null));

        Notification saved = capturedNotification();
        assertEquals(NotificationScope.GLOBAL, saved.getScope());
        assertEquals(Set.of(1L, 2L), recipientIds(saved));
    }

    @Test
    void getMyNotifications_returnsOnlyCurrentUsersPage() {
        NotificationResponse row = NotificationResponse.builder()
                .id(5L).type("USER_REGISTERED").title("t").message("m")
                .referenceType("USER").referenceId(9L).isRead(false).createdAt(LocalDateTime.now()).build();
        when(notificationRecipientRepository.findInbox(eq(10L), any()))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 20), 1));

        NotificationPageResponse response = service.getMyNotifications(10L, PageRequest.of(0, 20));

        assertEquals(1, response.getTotalItems());
        assertEquals(5L, response.getItems().get(0).getId());
        verify(notificationRecipientRepository).findInbox(eq(10L), any());
    }

    @Test
    void markAsRead_updatesOnlyOwnRecipientAndIsIdempotent() {
        Notification notification = Notification.builder()
                .id(100L).type("USER_REGISTERED").title("t").message("m")
                .referenceType("USER").referenceId(9L).createdAt(LocalDateTime.now()).build();
        NotificationRecipient recipient = NotificationRecipient.builder()
                .id(200L).notification(notification).userId(10L).isRead(false).build();
        when(notificationRecipientRepository.findByNotificationIdAndUserId(100L, 10L)).thenReturn(Optional.of(recipient));
        when(notificationRecipientRepository.save(any(NotificationRecipient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse first = service.markAsRead(10L, 100L);
        NotificationResponse second = service.markAsRead(10L, 100L);

        assertTrue(first.isRead());
        assertNotNull(first.getReadAt());
        assertTrue(second.isRead());
        verify(notificationRecipientRepository).save(recipient); // only first call changes state
    }

    @Test
    void markAsRead_rejectsOtherUsersNotification() {
        when(notificationRecipientRepository.findByNotificationIdAndUserId(100L, 10L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.markAsRead(10L, 100L));

        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void markAllAsRead_updatesOnlyCurrentUser() {
        when(notificationRecipientRepository.markAllRead(eq(10L), any(LocalDateTime.class))).thenReturn(3);
        when(notificationRecipientRepository.countByUserIdAndIsReadFalse(10L)).thenReturn(0L);

        MarkAllReadResponse response = service.markAllAsRead(10L);

        assertEquals(3, response.getUpdated());
        assertEquals(0, response.getUnreadCount());
        verify(notificationRecipientRepository).markAllRead(eq(10L), any(LocalDateTime.class));
    }

    @Test
    void recipientReadStatus_isIndependentPerRecipientRow() {
        Notification notification = Notification.builder().id(100L).type("T").title("t").message("m").createdAt(LocalDateTime.now()).build();
        NotificationRecipient user10 = NotificationRecipient.builder().id(1L).notification(notification).userId(10L).isRead(false).build();
        NotificationRecipient user11 = NotificationRecipient.builder().id(2L).notification(notification).userId(11L).isRead(false).build();

        when(notificationRecipientRepository.findByNotificationIdAndUserId(100L, 10L)).thenReturn(Optional.of(user10));
        when(notificationRecipientRepository.findByNotificationIdAndUserId(100L, 11L)).thenReturn(Optional.of(user11));
        when(notificationRecipientRepository.save(any(NotificationRecipient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.markAsRead(10L, 100L);

        assertTrue(user10.getIsRead());
        assertFalse(user11.getIsRead());
        assertNotNull(user10.getReadAt());
        assertEquals(null, user11.getReadAt());
    }

    private NotificationCommand command(String type, Long referenceId) {
        return commandWithTrigger(type, referenceId, null);
    }

    private NotificationCommand commandWithTrigger(String type, Long referenceId, Long triggeredByUserId) {
        return NotificationCommand.builder()
                .type(type)
                .title("Title")
                .message("Message")
                .referenceType(referenceId == null ? null : "USER")
                .referenceId(referenceId)
                .triggeredByUserId(triggeredByUserId)
                .includeTriggeringUser(false)
                .build();
    }

    private Notification capturedNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        return captor.getValue();
    }

    private Set<Long> recipientIds(Notification notification) {
        return notification.getRecipients().stream().map(NotificationRecipient::getUserId).collect(Collectors.toSet());
    }

    private User activeUser(Long id, String email, String roleName) {
        return User.builder()
                .id(id)
                .email(email)
                .passwordHash("x")
                .isActive(true)
                .role(Role.builder().id(99L).name(roleName).build())
                .build();
    }
}
