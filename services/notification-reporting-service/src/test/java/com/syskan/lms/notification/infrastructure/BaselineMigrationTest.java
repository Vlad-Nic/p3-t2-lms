package com.syskan.lms.notification.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.notification.support.MySqlTestBase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class BaselineMigrationTest extends MySqlTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("DELETE FROM notification_preferences");
        jdbc.update("DELETE FROM course_enrollment");
        jdbc.update("DELETE FROM course_projection");
        jdbc.update("DELETE FROM notifications");
        jdbc.update("DELETE FROM processed_events");
        jdbc.update("DELETE FROM report_snapshots");
    }

    @Test
    void flywayAppliedAllMigrations() {
        String version = jdbc.queryForObject(
                "SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank DESC LIMIT 1",
                String.class);
        assertThat(version).isEqualTo("4");
    }

    @Test
    void everyTableHasTheCommonColumns() {
        for (String table : new String[] {"notifications", "processed_events", "report_snapshots", "course_projection", "course_enrollment", "notification_preferences"}) {
            Integer columns = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                            + "AND table_name = ? AND column_name IN ('id', 'created_at', 'updated_at', 'created_by', 'version')",
                    Integer.class, table);
            assertThat(columns).as(table).isEqualTo(5);
        }
    }

    @Test
    void notificationStartsUnreadWithCommonColumnDefaults() {
        String id = insertNotification("ENROLLMENT_CONFIRMED", UUID.randomUUID().toString());

        assertThat(jdbc.queryForObject("SELECT is_read FROM notifications WHERE id = ?", Boolean.class, id)).isFalse();
        assertThat(jdbc.queryForObject("SELECT version FROM notifications WHERE id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT created_by FROM notifications WHERE id = ?", String.class, id))
                .isEqualTo("system");
    }

    @Test
    void sameEventNotifiesARecipientOnlyOnce() {
        String eventId = UUID.randomUUID().toString();
        String recipient = UUID.randomUUID().toString();
        insertNotification("COURSE_ARCHIVED", eventId, recipient);

        assertThatThrownBy(() -> insertNotification("COURSE_ARCHIVED", eventId, recipient))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void sameEventCanNotifySeveralRecipients() {
        String eventId = UUID.randomUUID().toString();
        insertNotification("COURSE_ARCHIVED", eventId, UUID.randomUUID().toString());
        insertNotification("COURSE_ARCHIVED", eventId, UUID.randomUUID().toString());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE source_event_id = ?",
                Integer.class, eventId)).isEqualTo(2);
    }

    @Test
    void notificationTypeMustBeKnown() {
        assertThatThrownBy(() -> insertNotification("SOMETHING_ELSE", UUID.randomUUID().toString()))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void sameEventIsProcessedOncePerConsumer() {
        String eventId = UUID.randomUUID().toString();
        insertProcessedEvent(eventId, "notification-enrollment");

        assertThatThrownBy(() -> insertProcessedEvent(eventId, "notification-enrollment"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void reportSnapshotStoresJson() {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO report_snapshots (id, metric, value) VALUES (?, ?, ?)",
                id, "enrollments_by_status", "{\"CONFIRMED\": 12, \"REJECTED\": 3}");

        Integer confirmed = jdbc.queryForObject(
                "SELECT JSON_EXTRACT(value, '$.CONFIRMED') FROM report_snapshots WHERE id = ?", Integer.class, id);
        assertThat(confirmed).isEqualTo(12);
    }

    @Test
    void reportSnapshotRejectsInvalidJson() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO report_snapshots (id, metric, value) VALUES (?, ?, ?)",
                UUID.randomUUID().toString(), "broken", "not json")).isInstanceOf(DataAccessException.class);
    }

    @Test
    void oldSingleColumnEventKeyIsGone() {
        Integer keys = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'notifications' "
                        + "AND index_name = 'uk_notifications_source_event'",
                Integer.class);
        assertThat(keys).isZero();
    }

    @Test
    void recipientListingIndexExists() {
        Integer columns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'notifications' "
                        + "AND index_name = 'idx_notifications_recipient_created'",
                Integer.class);
        assertThat(columns).isEqualTo(2);
    }

    private String insertNotification(String type, String sourceEventId) {
        return insertNotification(type, sourceEventId, UUID.randomUUID().toString());
    }

    private String insertNotification(String type, String sourceEventId, String recipientId) {
        String id = UUID.randomUUID().toString();
        jdbc.update(
                "INSERT INTO notifications (id, recipient_id, type, title, source_event_id) VALUES (?, ?, ?, ?, ?)",
                id, recipientId, type, "Enrollment confirmed", sourceEventId);
        return id;
    }

    private void insertProcessedEvent(String eventId, String consumer) {
        jdbc.update("INSERT INTO processed_events (id, event_id, consumer) VALUES (?, ?, ?)",
                UUID.randomUUID().toString(), eventId, consumer);
    }
}
