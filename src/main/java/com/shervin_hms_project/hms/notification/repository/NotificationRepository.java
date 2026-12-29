package com.shervin_hms_project.hms.notification.repository;

import com.shervin_hms_project.hms.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Optional<Notification> findTopByTypeOrderByIdDesc(String type);
}
