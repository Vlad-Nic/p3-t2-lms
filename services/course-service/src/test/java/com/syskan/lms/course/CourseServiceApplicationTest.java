package com.syskan.lms.course;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.syskan.lms.course.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Smoke test: proves the Spring app starts. Since Step 7 the app needs a database,
// so this test extends MySqlTestBase, which supplies a real MySQL in Docker.
@SpringBootTest
class CourseServiceApplicationTest extends MySqlTestBase {

    @Test
    void contextLoads() {
        // If Spring could not build the app (or Flyway failed), this test would fail before reaching here.
    }

    @Test
    void mainStartsTheApplication() {
        // Calls the real main() so the entry point is covered by tests too.
        // main() does not see @DynamicPropertySource, so we pass the test database as arguments.
        String[] args = {
                "--spring.datasource.url=" + MYSQL.getJdbcUrl(),
                "--spring.datasource.username=" + MYSQL.getUsername(),
                "--spring.datasource.password=" + MYSQL.getPassword()
        };
        assertThatCode(() -> CourseServiceApplication.main(args)).doesNotThrowAnyException();
    }
}
