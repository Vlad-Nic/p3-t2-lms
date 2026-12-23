package com.syskan.lms.review.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.review.support.MySqlTestBase;
import java.sql.Timestamp;
import java.time.Instant;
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
        jdbc.update("DELETE FROM outbox");
        jdbc.update("DELETE FROM reviews");
        jdbc.update("DELETE FROM eligibility_projection");
        jdbc.update("DELETE FROM processed_events");
    }

    @Test
    void flywayAppliedLatestVersion() {
        String version = jdbc.queryForObject(
                "SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank DESC LIMIT 1",
                String.class);
        assertThat(version).isEqualTo("2");
    }

    @Test
    void everyTableHasTheCommonColumns() {
        for (String table : new String[] {"reviews", "eligibility_projection", "processed_events", "outbox"}) {
            Integer columns = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                            + "AND table_name = ? AND column_name IN ('id', 'created_at', 'updated_at', 'created_by', 'version')",
                    Integer.class, table);
            assertThat(columns).as(table).isEqualTo(5);
        }
    }

    @Test
    void reviewIsSavedVisibleWithCommonColumnDefaults() {
        String enrollmentId = insertEligibility();
        String reviewId = insertReview(enrollmentId, 5);

        assertThat(UUID.fromString(reviewId)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT moderation_status FROM reviews WHERE id = ?", String.class, reviewId))
                .isEqualTo("VISIBLE");
        assertThat(jdbc.queryForObject("SELECT version FROM reviews WHERE id = ?", Long.class, reviewId)).isZero();
        assertThat(jdbc.queryForObject("SELECT created_by FROM reviews WHERE id = ?", String.class, reviewId))
                .isEqualTo("system");
    }

    @Test
    void ratingMustBeBetweenOneAndFive() {
        String enrollmentId = insertEligibility();

        assertThatThrownBy(() -> insertReview(enrollmentId, 0)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> insertReview(enrollmentId, 6)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void onlyOneReviewPerEnrollment() {
        String enrollmentId = insertEligibility();
        insertReview(enrollmentId, 4);

        assertThatThrownBy(() -> insertReview(enrollmentId, 3)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void reviewNeedsAnEligibilityRow() {
        String unknownEnrollment = UUID.randomUUID().toString();

        assertThatThrownBy(() -> insertReview(unknownEnrollment, 5)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void moderationStatusMustBeVisibleOrHidden() {
        String reviewId = insertReview(insertEligibility(), 5);

        jdbc.update("UPDATE reviews SET moderation_status = 'HIDDEN' WHERE id = ?", reviewId);
        assertThatThrownBy(() -> jdbc.update("UPDATE reviews SET moderation_status = 'WAITING' WHERE id = ?", reviewId))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void commentIsLimitedTo2000Characters() {
        String enrollmentId = insertEligibility();
        String tooLong = "a".repeat(2001);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO reviews (id, enrollment_id, course_id, learner_id, rating, comment) VALUES (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(), enrollmentId, UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), 5, tooLong))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void sameEventIsProcessedOncePerConsumer() {
        String eventId = UUID.randomUUID().toString();
        insertProcessedEvent(eventId, "review-eligibility");

        assertThatThrownBy(() -> insertProcessedEvent(eventId, "review-eligibility"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void listingIndexOnCourseAndStatusExists() {
        Integer columns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'reviews' "
                        + "AND index_name = 'idx_reviews_course_status'",
                Integer.class);
        assertThat(columns).isEqualTo(2);
    }

    private String insertEligibility() {
        String enrollmentId = UUID.randomUUID().toString();
        jdbc.update(
                "INSERT INTO eligibility_projection (id, enrollment_id, learner_id, course_id, completed_at) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(), enrollmentId, UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), Timestamp.from(Instant.now()));
        return enrollmentId;
    }

    private String insertReview(String enrollmentId, int rating) {
        String id = UUID.randomUUID().toString();
        jdbc.update(
                "INSERT INTO reviews (id, enrollment_id, course_id, learner_id, rating) VALUES (?, ?, ?, ?, ?)",
                id, enrollmentId, UUID.randomUUID().toString(), UUID.randomUUID().toString(), rating);
        return id;
    }

    private void insertProcessedEvent(String eventId, String consumer) {
        jdbc.update("INSERT INTO processed_events (id, event_id, consumer) VALUES (?, ?, ?)",
                UUID.randomUUID().toString(), eventId, consumer);
    }
}
