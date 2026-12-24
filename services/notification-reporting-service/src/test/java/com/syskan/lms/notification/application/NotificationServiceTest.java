package com.syskan.lms.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.syskan.lms.notification.common.ApiException;
import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.infrastructure.NotificationRepository;
import com.syskan.lms.notification.infrastructure.NotificationTypeCount;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notifications;

    private NotificationService service;

    private final UUID recipientId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new NotificationService(notifications);
    }

    @Test
    void myNotificationsComeFromTheRepository() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Notification> page = new PageImpl<>(List.of(notification()));
        when(notifications.findAllByRecipientId(recipientId, pageable)).thenReturn(page);

        assertThat(service.getMyNotifications(recipientId, pageable)).isSameAs(page);
    }

    @Test
    void unreadCountComesFromTheRepositoryForThatRecipient() {
        when(notifications.countByRecipientIdAndReadFalse(recipientId)).thenReturn(31L);

        assertThat(service.unreadCount(recipientId).unread()).isEqualTo(31);
    }

    @Test
    void recipientCanMarkTheirNotificationRead() {
        Notification n = notification();
        when(notifications.findById(n.getId())).thenReturn(Optional.of(n));
        when(notifications.save(n)).thenReturn(n);

        Notification result = service.markRead(n.getId(), recipientId);

        assertThat(result.isRead()).isTrue();
        assertThat(result.getReadAt()).isNotNull();
    }

    @Test
    void markingSomeoneElsesNotificationIsForbidden() {
        Notification n = notification();
        when(notifications.findById(n.getId())).thenReturn(Optional.of(n));

        assertThatThrownBy(() -> service.markRead(n.getId(), UUID.randomUUID()))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getCode()).isEqualTo("NOTIFICATION_NOT_ALLOWED");
                });
        assertThat(n.isRead()).isFalse();
        verify(notifications, never()).save(any());
    }

    @Test
    void markingAnUnknownNotificationIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(notifications.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(unknown, recipientId))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(e.getCode()).isEqualTo("NOTIFICATION_NOT_FOUND");
                });
    }

    @Test
    void summaryListsEveryTypeWithZeroForMissingOnes() {
        when(notifications.count()).thenReturn(3L);
        when(notifications.countByReadFalse()).thenReturn(2L);
        when(notifications.countByType()).thenReturn(List.of(
                count(NotificationType.ENROLLMENT_CONFIRMED, 2),
                count(NotificationType.REVIEW_POSTED, 1)));

        ReportSummary summary = service.getSummary();

        assertThat(summary.totalNotifications()).isEqualTo(3);
        assertThat(summary.unreadNotifications()).isEqualTo(2);
        assertThat(summary.notificationsByType()).hasSize(NotificationType.values().length)
                .containsEntry(NotificationType.ENROLLMENT_CONFIRMED, 2L)
                .containsEntry(NotificationType.REVIEW_POSTED, 1L)
                .containsEntry(NotificationType.ENROLLMENT_REJECTED, 0L)
                .containsEntry(NotificationType.ASSESSMENT_GRADED, 0L)
                .containsEntry(NotificationType.COURSE_ARCHIVED, 0L);
    }

    private Notification notification() {
        return new Notification(recipientId, NotificationType.ENROLLMENT_CONFIRMED, "Enrollment confirmed", null,
                UUID.randomUUID().toString());
    }

    private static NotificationTypeCount count(NotificationType type, long total) {
        return new NotificationTypeCount() {
            @Override
            public NotificationType getType() {
                return type;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }
}
