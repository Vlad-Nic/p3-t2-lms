package com.syskan.lms.notification.application;

import com.syskan.lms.notification.domain.NotificationType;
import java.util.Map;

public record ReportSummary(long totalNotifications, long unreadNotifications,
        Map<NotificationType, Long> notificationsByType) {
}
