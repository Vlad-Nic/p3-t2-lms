package com.syskan.lms.notification.application;

import com.syskan.lms.notification.common.ApiException;
import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.infrastructure.NotificationRepository;
import com.syskan.lms.notification.infrastructure.NotificationTypeCount;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public Page<Notification> getMyNotifications(UUID recipientId, Pageable pageable) {
        return notifications.findAllByRecipientId(recipientId, pageable);
    }

    @Transactional(readOnly = true)
    public UnreadCount unreadCount(UUID recipientId) {
        return new UnreadCount(notifications.countByRecipientIdAndReadFalse(recipientId));
    }

    @Transactional
    public Notification markRead(UUID notificationId, UUID callerId) {
        Notification notification = notifications.findById(notificationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND",
                        "Notification " + notificationId + " was not found"));
        if (!notification.isFor(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOTIFICATION_NOT_ALLOWED",
                    "Only the recipient can mark this notification as read");
        }
        notification.markRead();
        return notifications.save(notification);
    }

    @Transactional(readOnly = true)
    public ReportSummary getSummary() {
        Map<NotificationType, Long> byType = new EnumMap<>(NotificationType.class);
        for (NotificationType type : NotificationType.values()) {
            byType.put(type, 0L);
        }
        for (NotificationTypeCount count : notifications.countByType()) {
            byType.put(count.getType(), count.getTotal());
        }
        return new ReportSummary(notifications.count(), notifications.countByReadFalse(), byType);
    }
}
