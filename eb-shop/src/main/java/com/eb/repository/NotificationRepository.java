package com.eb.repository;

import com.eb.entity.Member;
import com.eb.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientOrderByCreatedAtDescNotificationIdDesc(Member recipient);

    long countByRecipientAndReadFalse(Member recipient);
}
