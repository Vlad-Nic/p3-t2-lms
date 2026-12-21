package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BaselineMigrationTest extends MySqlTestBase {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAppliedV1() {
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void coreTablesHaveCommonColumns() {
        for (String table : new String[]{"enrollments", "assessments", "questions", "attempts"}) {
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = ?
                    AND column_name IN ('id','created_at','updated_at','created_by','version')
                    """, Integer.class, table)).isEqualTo(5);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = ?
                    AND column_name = 'id' AND data_type = 'char' AND character_maximum_length = 36
                    """, Integer.class, table)).isEqualTo(1);
        }
    }

    @Test
    void newEnrollmentDefaultsToPendingAndHasAuditDefaults() {
        String id = uuid();
        jdbc.update("INSERT INTO enrollments (id, learner_id, course_id) VALUES (?, ?, ?)", id, uuid(), uuid());
        assertThat(jdbc.queryForObject("SELECT status FROM enrollments WHERE id = ?", String.class, id))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT version FROM enrollments WHERE id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT created_by FROM enrollments WHERE id = ?", String.class, id))
                .isEqualTo("system");
    }

    @Test
    void duplicateLiveEnrollmentsAreRejectedForAllLiveStatuses() {
        for (String status : new String[]{"PENDING", "CONFIRMED", "COMPLETED"}) {
            String learner = uuid();
            String course = uuid();
            enroll(learner, course, status);
            assertThatThrownBy(() -> enroll(learner, course, "PENDING"))
                    .isInstanceOf(DataAccessException.class);
        }
    }

    @Test
    void rejectedAndCancelledEnrollmentsPermitRetry() {
        String learner = uuid();
        String course = uuid();
        enroll(learner, course, "REJECTED");
        enroll(learner, course, "REJECTED");
        enroll(learner, course, "CANCELLED");
        enroll(learner, course, "PENDING");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE learner_id = ? AND course_id = ?",
                Integer.class, learner, course)).isEqualTo(4);
    }

    @Test
    void invalidEnrollmentStatusIsRejected() {
        assertThatThrownBy(() -> enroll(uuid(), uuid(), "INVALID")).isInstanceOf(DataAccessException.class);
    }

    @Test
    void assessmentDefaultsAndPassMarkAreEnforced() {
        String id = assessment(uuid());
        assertThat(jdbc.queryForObject("SELECT status FROM assessments WHERE id = ?", String.class, id))
                .isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("SELECT pass_mark FROM assessments WHERE id = ?", Integer.class, id))
                .isEqualTo(70);
        assertThatThrownBy(() -> jdbc.update("UPDATE assessments SET pass_mark = 101 WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void questionRequiresLocalAssessmentAndValidJson() {
        assertThatThrownBy(() -> question(uuid(), "[]")).isInstanceOf(DataAccessException.class);
        String assessment = assessment(uuid());
        assertThatThrownBy(() -> question(assessment, "invalid json")).isInstanceOf(DataAccessException.class);
        String id = question(assessment, "[{\"id\":\"a\",\"text\":\"Option A\"}]");
        assertThat(jdbc.queryForObject("SELECT JSON_LENGTH(options) FROM questions WHERE id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    @Test
    void aiQuestionsCanBeStoredAsDrafts() {
        String assessment = assessment(uuid());
        String id = uuid();
        jdbc.update("""
                INSERT INTO questions (id, assessment_id, `position`, prompt, type, options, correct_answers, source, status)
                VALUES (?, ?, 1, 'Prompt', 'TRUE_FALSE', '["true","false"]', '["true"]', 'AI_DRAFT', 'DRAFT')
                """, id, assessment);
        assertThat(jdbc.queryForObject("SELECT status FROM questions WHERE id = ?", String.class, id))
                .isEqualTo("DRAFT");
    }

    @Test
    void attemptRequiresLocalEnrollmentAndAssessmentAndValidScore() {
        String learner = uuid(), course = uuid();
        String assessment = assessment(course);
        String enrollment = enroll(learner, course, "CONFIRMED");
        assertThatThrownBy(() -> attempt(assessment, uuid(), learner, 1)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> attempt(uuid(), enrollment, learner, 1)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> attempt(assessment, enrollment, learner, 11)).isInstanceOf(DataAccessException.class);
        attempt(assessment, enrollment, learner, 8);
        attempt(assessment, enrollment, learner, 9);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE enrollment_id = ?", Integer.class, enrollment))
                .isEqualTo(2);
    }

    private String uuid() {
        return UUID.randomUUID().toString();
    }

    private String enroll(String learner, String course, String status) {
        String id = uuid();
        jdbc.update("INSERT INTO enrollments (id, learner_id, course_id, status) VALUES (?, ?, ?, ?)",
                id, learner, course, status);
        return id;
    }

    private String assessment(String course) {
        String id = uuid();
        jdbc.update("INSERT INTO assessments (id, course_id, title) VALUES (?, ?, 'Test quiz')", id, course);
        return id;
    }

    private String question(String assessment, String options) {
        String id = uuid();
        jdbc.update("""
                INSERT INTO questions (id, assessment_id, `position`, prompt, type, options, correct_answers)
                VALUES (?, ?, 1, 'Prompt', 'SINGLE_CHOICE', ?, '["a"]')
                """, id, assessment, options);
        return id;
    }

    private void attempt(String assessment, String enrollment, String learner, int score) {
        jdbc.update("""
                INSERT INTO attempts (id, assessment_id, enrollment_id, learner_id, score, max_score, passed, answers)
                VALUES (?, ?, ?, ?, ?, 10, ?, '[]')
                """, uuid(), assessment, enrollment, learner, score, score >= 7);
    }
}
