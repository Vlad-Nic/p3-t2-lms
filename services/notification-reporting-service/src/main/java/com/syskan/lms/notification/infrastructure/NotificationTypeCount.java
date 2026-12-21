package com.syskan.lms.notification.infrastructure;

import com.syskan.lms.notification.domain.NotificationType;

public interface NotificationTypeCount {

    NotificationType getType();

    long getTotal();
}
