package com.syskan.lms.course;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import java.util.UUID;
import com.syskan.lms.course.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Smoke test: proves the Spring app starts. Since Step 7 the app needs a database,
// so this test extends MySqlTestBase, which supplies a real MySQL in Docker.
// We do NOT call main() here: it would start a second app with its own database pool
// that never closes (review fix). main() is excluded from JaCoCo in pom.xml instead.
@SpringBootTest
class CourseServiceApplicationTest extends MySqlTestBase {

    @Test
    void contextLoads() {
        // If Spring could not build the app (or Flyway failed), this test would fail before reaching here.
    }

    @Test
    void gatewayHeadersAreNotTrustedByDefault(
            @Autowired WebApplicationContext context)
            throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/courses")
                        .header("X-User-Id", UUID.randomUUID()).header("X-User-Roles", "ADMIN"))
                .andExpect(MockMvcResultMatchers.status().isUnauthorized());
    }
}
