package com.shervin_hms_project.hms.notification.repository;

import com.shervin_hms_project.hms.notification.dto.NotificationResponse;
import com.shervin_hms_project.hms.notification.entity.NotificationRecipient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface NotificationRecipientRepository extends JpaRepository<NotificationRecipient, Long> {

    @Query(
            value = """
                    select new com.shervin_hms_project.hms.notification.dto.NotificationResponse(
                        r.notification.id,
                        r.notification.type,
                        r.notification.title,
                        r.notification.message,
                        r.notification.referenceType,
                        r.notification.referenceId,
                        r.isRead,
                        r.readAt,
                        r.notification.createdAt
                    )
                    from NotificationRecipient r
                    where r.userId = :userId
                    order by r.notification.createdAt desc, r.id desc
                    """,
            countQuery = """
                    select count(r)
                    from NotificationRecipient r
                    where r.userId = :userId
                    """)
    Page<NotificationResponse> findInbox(@Param("userId") Long userId, Pageable pageable);

    long countByUserIdAndIsReadFalse(Long userId);

    Optional<NotificationRecipient> findByNotificationIdAndUserId(Long notificationId, Long userId);

    boolean existsByNotificationIdAndUserId(Long notificationId, Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update NotificationRecipient r
               set r.isRead = true,
                   r.readAt = :readAt
             where r.userId = :userId
               and r.isRead = false
            """)
    int markAllRead(@Param("userId") Long userId, @Param("readAt") LocalDateTime readAt);
}
