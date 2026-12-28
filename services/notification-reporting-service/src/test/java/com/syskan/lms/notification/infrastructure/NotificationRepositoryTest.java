package com.syskan.lms.notification.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.notification.domain.Notification;
import com.syskan.lms.notification.domain.NotificationType;
import com.syskan.lms.notification.support.MySqlTestBase;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class NotificationRepositoryTest extends MySqlTestBase {

    @Autowired
    private NotificationRepository notifications;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID recipientId = UUID.randomUUID();

    @BeforeEach
    void emptyTable() {
        jdbc.update("DELETE FROM notifications");
    }

    @Test
    void savedNotificationGetsDatabaseColumns() {
        Notification saved = notifications.saveAndFlush(newNotification(recipientId, NotificationType.ENROLLMENT_CONFIRMED));

        Notification found = notifications.findById(saved.getId()).orElseThrow();
        assertThat(found.isRead()).isFalse();
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
        assertThat(found.getVersion()).isZero();
        assertThat(found.getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
        assertThat(found.getCreatedAt()).isEqualTo(saved.getCreatedAt());
        assertThat(found.getCreatedAt().getNano() % 1000).isZero();
    }

    @Test
    void recipientSeesOnlyTheirOwnNewestFirst() {
        Notification older = notifications.saveAndFlush(newNotification(recipientId, NotificationType.ENROLLMENT_CONFIRMED));
        Notification newer = notifications.saveAndFlush(newNotification(recipientId, NotificationType.ASSESSMENT_GRADED));
        notifications.saveAndFlush(newNotification(UUID.randomUUID(), NotificationType.REVIEW_POSTED));
        setCreatedAt(older, "2026-12-01T10:00:00Z");
        setCreatedAt(newer, "2026-12-02T10:00:00Z");

        Page<Notification> page = notifications.findAllByRecipientId(recipientId,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(page.getContent()).extracting(Notification::getId).containsExactly(newer.getId(), older.getId());
    }

    @Test
    void unreadCountIgnoresReadNotificationsAndOtherRecipients() {
        for (int i = 0; i < 25; i++) {
            notifications.saveAndFlush(newNotification(recipientId, NotificationType.ASSESSMENT_GRADED));
        }
        Notification read = notifications.saveAndFlush(newNotification(recipientId, NotificationType.ENROLLMENT_CONFIRMED));
        read.markRead();
        notifications.saveAndFlush(read);
        notifications.saveAndFlush(newNotification(UUID.randomUUID(), NotificationType.REVIEW_POSTED));

        assertThat(notifications.countByRecipientIdAndReadFalse(recipientId)).isEqualTo(25);
    }

    @Test
    void sameSourceEventCannotNotifyTheSameRecipientTwice() {
        Notification first = notifications.saveAndFlush(newNotification(recipientId, NotificationType.REVIEW_POSTED));
        Notification duplicate = new Notification(recipientId, NotificationType.REVIEW_POSTED, "Again", null,
                first.getSourceEventId());

        assertThat(notifications.existsBySourceEventIdAndRecipientId(first.getSourceEventId(), recipientId)).isTrue();
        assertThat(notifications.existsBySourceEventIdAndRecipientId(first.getSourceEventId(), UUID.randomUUID())).isFalse();
        assertThat(notifications.existsBySourceEventIdAndRecipientId("unknown", recipientId)).isFalse();
        assertThatThrownBy(() -> notifications.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void oneSourceEventCanNotifyManyRecipients() {
        String eventId = UUID.randomUUID().toString();
        notifications.saveAndFlush(new Notification(recipientId, NotificationType.COURSE_ARCHIVED, "Archived", null, eventId));
        notifications.saveAndFlush(new Notification(UUID.randomUUID(), NotificationType.COURSE_ARCHIVED, "Archived", null, eventId));

        assertThat(notifications.count()).isEqualTo(2);
    }

    @Test
    void markReadIsStoredAndBumpsVersion() {
        Notification saved = notifications.saveAndFlush(newNotification(recipientId, NotificationType.COURSE_ARCHIVED));

        saved.markRead();
        Notification updated = notifications.saveAndFlush(saved);

        Notification found = notifications.findById(saved.getId()).orElseThrow();
        assertThat(found.isRead()).isTrue();
        assertThat(found.getReadAt()).isEqualTo(saved.getReadAt());
        assertThat(updated.getVersion()).isEqualTo(1);
    }

    @Test
    void countsUnreadAndGroupsByType() {
        notifications.saveAndFlush(newNotification(recipientId, NotificationType.ENROLLMENT_CONFIRMED));
        notifications.saveAndFlush(newNotification(recipientId, NotificationType.ENROLLMENT_CONFIRMED));
        Notification read = notifications.saveAndFlush(newNotification(recipientId, NotificationType.REVIEW_POSTED));
        read.markRead();
        notifications.saveAndFlush(read);

        Map<NotificationType, Long> byType = notifications.countByType().stream()
                .collect(Collectors.toMap(NotificationTypeCount::getType, NotificationTypeCount::getTotal));

        assertThat(notifications.count()).isEqualTo(3);
        assertThat(notifications.countByReadFalse()).isEqualTo(2);
        assertThat(byType).containsOnly(
                Map.entry(NotificationType.ENROLLMENT_CONFIRMED, 2L),
                Map.entry(NotificationType.REVIEW_POSTED, 1L));
    }

    private Notification newNotification(UUID recipient, NotificationType type) {
        return new Notification(recipient, type, "Title", "Body", UUID.randomUUID().toString());
    }

    private void setCreatedAt(Notification n, String instant) {
        jdbc.update("UPDATE notifications SET created_at = ? WHERE id = ?",
                Timestamp.from(Instant.parse(instant)), n.getId().toString());
    }
}
