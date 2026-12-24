package com.syskan.lms.notification.infrastructure;

import com.syskan.lms.notification.domain.Notification;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findAllByRecipientId(UUID recipientId, Pageable pageable);

    boolean existsBySourceEventIdAndRecipientId(String sourceEventId, UUID recipientId);

    long countByReadFalse();

    long countByRecipientIdAndReadFalse(UUID recipientId);

    @Query("select n.type as type, count(n) as total from Notification n group by n.type")
    List<NotificationTypeCount> countByType();
}
