package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class MessagingMigrationTest extends MySqlTestBase {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAppliedMessagingMigration() {
        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM flyway_schema_history
                WHERE version = '2' AND success = 1
                """,
                Integer.class
        )).isEqualTo(1);
    }

    @Test
    void flywayAppliedFailedStatusMigration() {
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '3' AND success = 1",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void outboxAcceptsFailedStatus() {
        String id = insertOutbox();
        jdbc.update("UPDATE outbox SET status = 'FAILED', retry_count = 4 WHERE id = ?", id);
        assertThat(jdbc.queryForObject("SELECT status FROM outbox WHERE id = ?", String.class, id))
                .isEqualTo("FAILED");
    }

    @Test
    void messagingTablesHaveCommonColumns() {
        for (String table : new String[]{
                "outbox", "processed_events"}) {

            assertThat(jdbc.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM information_schema.columns
                    WHERE table_schema = DATABASE()
                      AND table_name = ?
                      AND column_name IN (
                          'id', 'created_at', 'updated_at',
                          'created_by', 'version'
                      )
                    """,
                    Integer.class,
                    table
            )).isEqualTo(5);
        }
    }

    @Test
    void outboxDefaultsToNewAndZeroRetries() {
        String id = insertOutbox();

        assertThat(jdbc.queryForObject(
                "SELECT status FROM outbox WHERE id = ?",
                String.class,
                id
        )).isEqualTo("NEW");

        assertThat(jdbc.queryForObject(
                "SELECT retry_count FROM outbox WHERE id = ?",
                Integer.class,
                id
        )).isZero();
    }

    @Test
    void outboxCanBeMarkedAsSent() {
        String id = insertOutbox();

        jdbc.update(
                """
                UPDATE outbox
                SET status = 'SENT',
                    published_at = CURRENT_TIMESTAMP(6)
                WHERE id = ?
                """,
                id
        );

        assertThat(jdbc.queryForObject(
                "SELECT status FROM outbox WHERE id = ?",
                String.class,
                id
        )).isEqualTo("SENT");
    }

    @Test
    void outboxRejectsInvalidStatus() {
        String id = insertOutbox();

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE outbox SET status = 'INVALID' WHERE id = ?",
                id
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    void outboxRejectsNegativeRetryCount() {
        String id = insertOutbox();

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE outbox SET retry_count = -1 WHERE id = ?",
                id
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    void duplicateProcessedEventIsRejected() {
        String eventId = UUID.randomUUID().toString();

        insertProcessedEvent(eventId, "enrollment-assessment-service");

        assertThatThrownBy(() ->
                insertProcessedEvent(
                        eventId,
                        "enrollment-assessment-service"
                )
        ).isInstanceOf(DataAccessException.class);
    }

    @Test
    void differentConsumersCanProcessSameEvent() {
        String eventId = UUID.randomUUID().toString();

        insertProcessedEvent(eventId, "consumer-one");
        insertProcessedEvent(eventId, "consumer-two");

        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM processed_events
                WHERE event_id = ?
                """,
                Integer.class,
                eventId
        )).isEqualTo(2);
    }

    private String insertOutbox() {
        String id = UUID.randomUUID().toString();

        jdbc.update(
                """
                INSERT INTO outbox (
                    id,
                    aggregate_type,
                    aggregate_id,
                    event_type,
                    topic,
                    message_key,
                    payload
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                "ASSESSMENT_ATTEMPT",
                UUID.randomUUID().toString(),
                "AssessmentGraded",
                "lms.assessment.events",
                UUID.randomUUID().toString(),
                """
                {"eventType":"AssessmentGraded"}
                """
        );

        return id;
    }

    private void insertProcessedEvent(
            String eventId, String consumerName) {

        jdbc.update(
                """
                INSERT INTO processed_events (
                    id,
                    event_id,
                    event_type,
                    consumer_name
                )
                VALUES (?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                eventId,
                "CourseValidated",
                consumerName
        );
    }
}
