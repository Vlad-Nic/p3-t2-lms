package com.syskan.lms.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationTest {

    private final UUID recipientId = UUID.randomUUID();

    @Test
    void newNotificationIsUnreadForItsRecipient() {
        Notification n = new Notification(recipientId, NotificationType.ENROLLMENT_CONFIRMED,
                "Enrollment confirmed", "You are enrolled in Java 101", "evt-1");

        assertThat(n.getId()).isNotNull();
        assertThat(n.getRecipientId()).isEqualTo(recipientId);
        assertThat(n.getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
        assertThat(n.getTitle()).isEqualTo("Enrollment confirmed");
        assertThat(n.getBody()).isEqualTo("You are enrolled in Java 101");
        assertThat(n.getSourceEventId()).isEqualTo("evt-1");
        assertThat(n.isRead()).isFalse();
        assertThat(n.getReadAt()).isNull();
        assertThat(n.getCreatedBy()).isEqualTo("system");
        assertThat(n.getCreatedAt()).isNull();
        assertThat(n.getUpdatedAt()).isNull();
        assertThat(n.getVersion()).isNull();
    }

    @Test
    void isForOnlyTheRecipient() {
        Notification n = new Notification(recipientId, NotificationType.REVIEW_POSTED, "Review posted", null, "evt-2");

        assertThat(n.isFor(recipientId)).isTrue();
        assertThat(n.isFor(UUID.randomUUID())).isFalse();
    }

    @Test
    void markReadRecordsTheTimeOnce() {
        Notification n = new Notification(recipientId, NotificationType.ASSESSMENT_GRADED, "Graded", null, "evt-3");
        Instant before = Instant.now().truncatedTo(ChronoUnit.MICROS);

        n.markRead();
        Instant firstReadAt = n.getReadAt();
        n.markRead();

        assertThat(n.isRead()).isTrue();
        assertThat(firstReadAt).isBetween(before, Instant.now());
        assertThat(firstReadAt.getNano() % 1000).isZero();
        assertThat(n.getReadAt()).isEqualTo(firstReadAt);
    }

    @Test
    void titleIsRequired() {
        assertThatThrownBy(() -> new Notification(recipientId, NotificationType.COURSE_ARCHIVED, null, null, "e"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("title is required");
        assertThatThrownBy(() -> new Notification(recipientId, NotificationType.COURSE_ARCHIVED, "  ", null, "e"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recipientTypeAndSourceEventAreRequired() {
        assertThatThrownBy(() -> new Notification(null, NotificationType.COURSE_ARCHIVED, "t", null, "e"))
                .isInstanceOf(NullPointerException.class).hasMessage("recipientId is required");
        assertThatThrownBy(() -> new Notification(recipientId, null, "t", null, "e"))
                .isInstanceOf(NullPointerException.class).hasMessage("type is required");
        assertThatThrownBy(() -> new Notification(recipientId, NotificationType.COURSE_ARCHIVED, "t", null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("sourceEventId is required");
    }
}
