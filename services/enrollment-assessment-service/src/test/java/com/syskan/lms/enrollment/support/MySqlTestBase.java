package com.syskan.lms.enrollment.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

// Every test that needs a database extends this class.
// It starts ONE real MySQL 8.4 in Docker (Testcontainers) for the whole test run,
// and points Spring's datasource at it. No H2: we test on the same engine we run on.
public abstract class MySqlTestBase {

    // "static" = shared by all test classes, so MySQL starts only once (it takes a
    // few seconds).
    protected static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4"))
            .withDatabaseName("enrollment_assessment_db");

    static {
        // Testcontainers stops and removes this container automatically when the tests
        // finish.
        MYSQL.start();
    }

    // Replaces the url/username/password from application.yml with the container's
    // values.
    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        // Integration tests explicitly drive the relay; never contact a real broker in the background.
        registry.add("lms.outbox.enabled", () -> false);
        registry.add("lms.saga.timeout-enabled", () -> false);
        registry.add("lms.messaging.course-replies-enabled", () -> false);
    }
}
