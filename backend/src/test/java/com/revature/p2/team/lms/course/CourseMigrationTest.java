package com.revature.p2.team.lms.course;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Runs every team migration (V1..V10) on an in-memory H2 database in MySQL mode,
// then checks that the Module 2 tables exist and that their rules are enforced.
// It does not start Spring, so it is fast and only tests the SQL.
class CourseMigrationTest {

    // Own database name so this test never shares tables with other tests.
    private static final String URL = "jdbc:h2:mem:course_migration_test;"
            + "MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    // H2 standard error codes, so each "rejects" test proves the RIGHT rule
    // stopped the insert (not, for example, a missing table).
    private static final String CHECK_VIOLATION = "23513";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FOREIGN_KEY_VIOLATION = "23506";

    // ONE connection shared by Flyway and every test.
    // Why: H2 2.4 ties a CHECK constraint to the session that created it.
    // If Flyway's connection closes, later inserts fail with
    // "Check constraint invalid ... database has been closed".
    // suppressClose = true keeps that one connection open until @AfterAll.
    private static SingleConnectionDataSource dataSource;

    @BeforeAll
    static void migrate() {
        dataSource = new SingleConnectionDataSource(URL, "sa", "", true);
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @AfterAll
    static void closeConnection() {
        dataSource.destroy();
    }

    // Helper: run one INSERT/UPDATE statement.
    private static void execute(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    // Helper: read a single number, for example a COUNT(*) or an id.
    private static long queryLong(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }

    // Helper: the insert must fail, and with the expected kind of rule.
    private static void assertRejected(String expectedSqlState, String sql) {
        SQLException error = assertThrows(SQLException.class, () -> execute(sql));
        assertEquals(expectedSqlState, error.getSQLState(), error.getMessage());
    }

    @Test
    void createsAllFourCourseTablesWithAuditAndSoftDeleteColumns() throws SQLException {
        for (String table : new String[] {
                "course_categories", "courses", "course_objectives", "course_prerequisites"}) {
            // Selecting the shared columns fails if a table or column is missing.
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT id, is_active, created_at, "
                         + "created_by, modified_at, modified_by FROM " + table)) {
                assertEquals(6, result.getMetaData().getColumnCount(), table);
            }
        }
    }

    @Test
    void newCourseDefaultsToActiveDraftWithoutCategoryOrTrainer() throws SQLException {
        execute("INSERT INTO courses (title, description) VALUES ('Draft course', 'Plan')");

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT status, is_active, category_id, "
                     + "trainer_id FROM courses WHERE title = 'Draft course'")) {
            assertTrue(result.next());
            assertEquals("DRAFT", result.getString("status"));
            assertTrue(result.getBoolean("is_active"));
            assertNull(result.getObject("category_id"));
            assertNull(result.getObject("trainer_id"));
        }
    }

    @Test
    void storesObjectivesAndPrerequisiteLinkForACourse() throws SQLException {
        execute("INSERT INTO course_categories (name) VALUES ('Java')");
        long categoryId = queryLong("SELECT id FROM course_categories WHERE name = 'Java'");
        execute("INSERT INTO courses (title, description, category_id) VALUES "
                + "('Java Basics', 'Intro', " + categoryId + "), "
                + "('Spring Boot', 'Web apps', " + categoryId + ")");
        long basics = queryLong("SELECT id FROM courses WHERE title = 'Java Basics'");
        long spring = queryLong("SELECT id FROM courses WHERE title = 'Spring Boot'");

        execute("INSERT INTO course_objectives (course_id, position, objective_text) VALUES "
                + "(" + spring + ", 1, 'Build a REST API'), (" + spring + ", 2, 'Use JPA')");
        execute("INSERT INTO course_prerequisites (course_id, prerequisite_course_id) VALUES ("
                + spring + ", " + basics + ")");

        assertEquals(2, queryLong("SELECT COUNT(*) FROM course_objectives WHERE course_id = " + spring));
        assertEquals(basics, queryLong("SELECT prerequisite_course_id FROM course_prerequisites "
                + "WHERE course_id = " + spring));
    }

    @Test
    void rejectsUnknownStatus() {
        assertRejected(CHECK_VIOLATION,
                "INSERT INTO courses (title, description, status) VALUES ('Bad', 'x', 'DELETED')");
    }

    @Test
    void rejectsDuplicateCategoryName() throws SQLException {
        execute("INSERT INTO course_categories (name) VALUES ('Cloud')");
        assertRejected(UNIQUE_VIOLATION, "INSERT INTO course_categories (name) VALUES ('Cloud')");
    }

    @Test
    void rejectsCourseThatRequiresItself() throws SQLException {
        execute("INSERT INTO courses (title, description) VALUES ('Loop', 'x')");
        long id = queryLong("SELECT id FROM courses WHERE title = 'Loop'");
        assertRejected(CHECK_VIOLATION,
                "INSERT INTO course_prerequisites (course_id, prerequisite_course_id) VALUES ("
                        + id + ", " + id + ")");
    }

    @Test
    void rejectsObjectiveWithZeroPosition() throws SQLException {
        execute("INSERT INTO courses (title, description) VALUES ('Positions', 'x')");
        long id = queryLong("SELECT id FROM courses WHERE title = 'Positions'");
        assertRejected(CHECK_VIOLATION,
                "INSERT INTO course_objectives (course_id, position, objective_text) VALUES ("
                        + id + ", 0, 'Bad')");
    }

    @Test
    void rejectsTrainerThatIsNotAUser() {
        assertRejected(FOREIGN_KEY_VIOLATION,
                "INSERT INTO courses (title, description, trainer_id) VALUES ('Ghost', 'x', 999999)");
    }
}
