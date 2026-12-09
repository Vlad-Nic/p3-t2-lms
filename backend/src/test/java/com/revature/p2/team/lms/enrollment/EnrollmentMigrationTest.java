package com.revature.p2.team.lms.enrollment;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentMigrationTest {

    @Test
    void flyway_createsEnrollmentTable() throws Exception {

        String url = "jdbc:h2:mem:enrollment_migration_test;"
                + "MODE=MySQL;"
                + "DATABASE_TO_LOWER=TRUE;"
                + "DB_CLOSE_DELAY=-1";

        Flyway flyway = Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();

        try (Connection connection =
                     DriverManager.getConnection(url, "sa", "");

             Statement statement = connection.createStatement();

             ResultSet result = statement.executeQuery(
                     "SELECT id, learner_id, course_id, status, "
                     + "enrolled_at, is_active, created_at, "
                     + "created_by, modified_at, modified_by "
                     + "FROM enrollment")) {

            assertNotNull(result);
        }
    }
}
