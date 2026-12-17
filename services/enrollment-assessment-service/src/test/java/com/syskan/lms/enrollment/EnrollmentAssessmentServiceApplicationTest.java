package com.syskan.lms.enrollment;

import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Smoke test: proves the Spring app starts. Since Step 7 the app needs a database,
// so this test extends MySqlTestBase, which supplies a real MySQL in Docker.
// We do NOT call main() here: it would start a second app with its own database pool
// that never closes (review fix). main() is excluded from JaCoCo in pom.xml instead.
@SpringBootTest
class EnrollmentAssessmentServiceApplicationTest extends MySqlTestBase {

    @Test
    void contextLoads() {
        // If Spring could not build the app (or Flyway failed), this test would fail before reaching here.
    }
}
