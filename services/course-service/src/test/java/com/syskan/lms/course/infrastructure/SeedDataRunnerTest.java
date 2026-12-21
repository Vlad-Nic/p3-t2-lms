package com.syskan.lms.course.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.course.domain.CourseStatus;
import com.syskan.lms.course.support.MySqlTestBase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// Proves ADR 0001 seed scripts run cleanly on real MySQL 8.4, use Kervin's fixed trainer IDs,
// and are idempotent when executed more than once.
@SpringBootTest(properties = {
        "app.seed.enabled=true",
        "app.seed.environment=dev"
})
class SeedDataRunnerTest extends MySqlTestBase {
    private static final UUID TRAINER_1 = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID TRAINER_2 = UUID.fromString("20000000-0000-4000-8000-000000000002");

    @Autowired SeedDataRunner runner;
    @Autowired CourseRepository courses;
    @Autowired CategoryRepository categories;

    @BeforeEach
    void cleanDatabase() {
        courses.deleteAll();
        categories.deleteAll();
    }

    @Test
    void devSeedLoadsFixedTrainerCoursesAndIsIdempotent() {
        runner.run(null);

        assertThat(categories.count()).isEqualTo(3);
        assertThat(courses.count()).isEqualTo(5);
        assertThat(courses.findAll())
                .extracting(course -> course.getTrainerId())
                .containsOnly(TRAINER_1, TRAINER_2);
        assertThat(courses.findAll())
                .extracting(course -> course.getStatus())
                .contains(CourseStatus.PUBLISHED, CourseStatus.DRAFT, CourseStatus.ARCHIVED);

        // Running the seed a second time must not duplicate rows or fail.
        runner.run(null);

        assertThat(categories.count()).isEqualTo(3);
        assertThat(courses.count()).isEqualTo(5);
    }

    @Test
    void testAndStageSeedsLoadCleanlyAndUnknownEnvironmentIsRejected() {
        runner.seed("test");
        assertThat(categories.count()).isEqualTo(1);
        assertThat(courses.count()).isEqualTo(1);

        courses.deleteAll();
        categories.deleteAll();

        runner.seed("stage");
        assertThat(categories.count()).isEqualTo(2);
        assertThat(courses.count()).isEqualTo(2);

        assertThatThrownBy(() -> runner.seed("prod"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported seed environment");
    }
}