package com.revature.p2.team.lms.enrollment;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentMigrationTest {

    private static final String URL =
            "jdbc:h2:mem:assessment_migration_test;"
            + "MODE=MySQL;"
            + "DATABASE_TO_LOWER=TRUE;"
            + "DB_CLOSE_DELAY=-1";

    @BeforeAll
    static void migrateDatabase() {

        Flyway flyway = Flyway.configure()
                .dataSource(URL, "sa", "")
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();
    }

    @Test
    void flyway_createsAssessmentTable() throws Exception {

        assertTableExists(
                "SELECT id, course_id, title, description, "
                + "status, passing_percentage, is_active, "
                + "created_at, created_by, modified_at, "
                + "modified_by FROM assessment");
    }

    @Test
    void flyway_createsQuestionTable() throws Exception {

        assertTableExists(
                "SELECT id, assessment_id, question_text, "
                + "points, display_order, is_active, "
                + "created_at, created_by, modified_at, "
                + "modified_by FROM question");
    }

    @Test
    void flyway_createsQuestionOptionTable() throws Exception {

        assertTableExists(
                "SELECT id, question_id, option_text, "
                + "is_correct, display_order, is_active, "
                + "created_at, created_by, modified_at, "
                + "modified_by FROM question_option");
    }

    @Test
    void flyway_createsAssessmentAttemptTable() throws Exception {

        assertTableExists(
                "SELECT id, assessment_id, enrollment_id, "
                + "score, max_score, passed, submitted_at, "
                + "is_active, created_at, created_by, "
                + "modified_at, modified_by "
                + "FROM assessment_attempt");
    }

    @Test
    void flyway_createsAttemptAnswerTable() throws Exception {

        assertTableExists(
                "SELECT id, attempt_id, question_id, "
                + "selected_option_id, awarded_points, "
                + "is_active, created_at, created_by, "
                + "modified_at, modified_by "
                + "FROM attempt_answer");
    }

    private void assertTableExists(String sql)
            throws Exception {

        try (Connection connection =
                     DriverManager.getConnection(URL, "sa", "");

             Statement statement =
                     connection.createStatement();

             ResultSet result =
                     statement.executeQuery(sql)) {

            assertNotNull(result);
        }
    }
}