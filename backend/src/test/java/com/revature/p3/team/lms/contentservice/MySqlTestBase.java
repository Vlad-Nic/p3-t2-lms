
package com.revature.p3.team.lms.contentservice;

import org.flywaydb.core.Flyway;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

@Testcontainers
public abstract class MySqlTestBase {

    @Container
    protected static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.0.36")
                    .withDatabaseName("content_db")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {

        // Start MySQL before Spring initializes its application context.
        MYSQL.start();

        // Run Flyway migrations before Hibernate validates the schema.
        Flyway.configure()
                .dataSource(
                        MYSQL.getJdbcUrl(),
                        MYSQL.getUsername(),
                        MYSQL.getPassword()
                )
                .locations("classpath:db/migration")
                .load()
                .migrate();

        // ===== DEBUG: dump the actual course_module DDL =====
        try (
                Connection connection = DriverManager.getConnection(
                        MYSQL.getJdbcUrl(),
                        MYSQL.getUsername(),
                        MYSQL.getPassword()
                );
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        "SHOW CREATE TABLE course_module"
                )
        ) {
            if (result.next()) {
                System.out.println(result.getString(2));
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to inspect course_module DDL", e);
        }
        // ===== END DEBUG =====

        registry.add("DB_URL", MYSQL::getJdbcUrl);
        registry.add("DB_USERNAME", MYSQL::getUsername);
        registry.add("DB_PASSWORD", MYSQL::getPassword);

        registry.add(
                "spring.jpa.hibernate.ddl-auto",
                () -> "validate"
        );

        registry.add(
                "spring.jpa.properties.hibernate.type.preferred_uuid_jdbc_type",
                () -> "CHAR"
        );
    }
}
