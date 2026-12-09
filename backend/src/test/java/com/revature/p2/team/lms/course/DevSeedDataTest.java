package com.revature.p2.team.lms.course;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Checks that the demo data in data-dev.sql loads on top of the real
// migrations (V1..latest) and follows the Module 2 rules.
// Why: data-dev.sql is not loaded automatically (sql.init.mode = never), so a
// typo or a broken foreign key would only show up during the demo.
// Runs on H2 in MySQL mode, like CourseMigrationTest, with its own database.
class DevSeedDataTest {

    private static final String URL = "jdbc:h2:mem:dev_seed_data_test;"
            + "MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    // One shared open connection; H2 2.4 CHECK constraints need it (see CourseMigrationTest).
    private static SingleConnectionDataSource dataSource;

    @BeforeAll
    static void migrateAndSeed() throws SQLException {
        dataSource = new SingleConnectionDataSource(URL, "sa", "", true);
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        // Loaded twice: INSERT IGNORE must make a second run harmless.
        loadSeedFile();
        loadSeedFile();
    }

    @AfterAll
    static void closeConnection() {
        dataSource.destroy();
    }

    private static void loadSeedFile() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("data-dev.sql"));
        }
    }

    private static long count(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }

    @Test
    void seedsTenRowsPerCourseTableWithoutDuplicatesOnASecondRun() throws SQLException {
        assertEquals(10, count("SELECT COUNT(*) FROM course_categories"));
        assertEquals(10, count("SELECT COUNT(*) FROM courses"));
        assertEquals(15, count("SELECT COUNT(*) FROM course_objectives"));
        assertEquals(10, count("SELECT COUNT(*) FROM course_prerequisites"));
    }

    @Test
    void catalogueShowsSixPublishedActiveCourses() throws SQLException {
        assertEquals(6, count("SELECT COUNT(*) FROM courses WHERE status = 'PUBLISHED' AND is_active = TRUE"));
    }

    @Test
    void everyPublishedCourseMeetsThePublishRules() throws SQLException {
        // Same rules as CourseService.publish: active category, a trainer, at least one active objective.
        assertEquals(0, count("SELECT COUNT(*) FROM courses c "
                + "LEFT JOIN course_categories cat ON cat.id = c.category_id "
                + "WHERE c.status = 'PUBLISHED' AND c.is_active = TRUE AND ("
                + "cat.id IS NULL OR cat.is_active = FALSE OR c.trainer_id IS NULL OR NOT EXISTS ("
                + "SELECT 1 FROM course_objectives o WHERE o.course_id = c.id AND o.is_active = TRUE))"));
    }

    @Test
    void everyAssignedTrainerHasTheTrainerRole() throws SQLException {
        assertEquals(0, count("SELECT COUNT(*) FROM courses c WHERE c.trainer_id IS NOT NULL AND NOT EXISTS ("
                + "SELECT 1 FROM user_roles ur JOIN roles r ON r.id = ur.role_id "
                + "WHERE ur.user_id = c.trainer_id AND r.name = 'TRAINER')"));
    }

    @Test
    void objectivePositionsRunFromOneWithoutGaps() throws SQLException {
        // For each course, the highest position equals the number of objectives.
        assertEquals(0, count("SELECT COUNT(*) FROM (SELECT course_id FROM course_objectives "
                + "WHERE is_active = TRUE GROUP BY course_id "
                + "HAVING MIN(position) <> 1 OR MAX(position) <> COUNT(*)) gaps"));
    }
}
