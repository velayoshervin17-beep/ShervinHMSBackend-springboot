package com.shervin_hms_project.hms.notification;

import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.notification.entity.Notification;
import com.shervin_hms_project.hms.notification.enums.NotificationScope;
import com.shervin_hms_project.hms.notification.event.UserRegisteredEvent;
import com.shervin_hms_project.hms.notification.repository.NotificationRecipientRepository;
import com.shervin_hms_project.hms.notification.repository.NotificationRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@SpringBootTest
class NotificationTransactionIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationRecipientRepository notificationRecipientRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void beforeCommitListenerPersistsNotificationAndRecipientInTheBusinessTransaction() {
        List<User> admins = userRepository.findByRole_NameIgnoreCaseAndIsActiveTrue("SUPER_ADMIN");
        assumeFalse(admins.isEmpty(), "Requires an active SUPER_ADMIN recipient");

        long before = notificationRepository.count();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // BEFORE_COMMIT listeners run when the transaction commits, after the callback returns.
        tx.executeWithoutResult(status -> eventPublisher.publishEvent(new UserRegisteredEvent(
                987654321L,
                "tx-success@hms.local",
                "TEST_ROLE",
                null
        )));

        Notification created = notificationRepository.findTopByTypeOrderByIdDesc("USER_REGISTERED")
                .orElseThrow(() -> new IllegalStateException("Notification was not created before commit"));
        Long createdId = created.getId();

        try {
            assertEquals(before + 1, notificationRepository.count());
            assertEquals(NotificationScope.ROLE, created.getScope());
            assertEquals("USER", created.getReferenceType());
            assertEquals(987654321L, created.getReferenceId());
            assertTrue(admins.stream().anyMatch(admin ->
                    notificationRecipientRepository.existsByNotificationIdAndUserId(createdId, admin.getId())));
        } finally {
            notificationRepository.deleteById(createdId);
        }
    }

    @Test
    void rolledBackBusinessTransactionLeavesNoNotificationRecords() {
        List<User> admins = userRepository.findByRole_NameIgnoreCaseAndIsActiveTrue("SUPER_ADMIN");
        assumeFalse(admins.isEmpty(), "Requires an active SUPER_ADMIN recipient");

        long before = notificationRepository.count();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () ->
                tx.executeWithoutResult(status -> {
                    eventPublisher.publishEvent(new UserRegisteredEvent(
                            987654322L,
                            "tx-rollback@hms.local",
                            "TEST_ROLE",
                            null
                    ));
                    throw new IllegalStateException("force business rollback");
                }));

        assertEquals("force business rollback", thrown.getMessage());
        assertEquals(before, notificationRepository.count());
    }
}
