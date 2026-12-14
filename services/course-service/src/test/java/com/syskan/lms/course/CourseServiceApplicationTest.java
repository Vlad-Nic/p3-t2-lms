package com.syskan.lms.course;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Smoke test: proves the Spring app starts. It needs no database yet.
@SpringBootTest
class CourseServiceApplicationTest {

    @Test
    void contextLoads() {
        // If Spring could not build the app, this test would fail before reaching here.
    }

    @Test
    void mainStartsTheApplication() {
        // Calls the real main() so the entry point is covered by tests too.
        assertThatCode(() -> CourseServiceApplication.main(new String[] {}))
                .doesNotThrowAnyException();
    }
}
