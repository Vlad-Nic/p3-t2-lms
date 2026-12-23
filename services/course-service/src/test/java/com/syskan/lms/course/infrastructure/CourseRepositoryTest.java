package com.syskan.lms.course.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.domain.CourseLevel;
import com.syskan.lms.course.domain.CourseStatus;
import com.syskan.lms.course.support.MySqlTestBase;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

// TDD: written BEFORE the Category/Course classes and the two repositories exist.
// Rollback undoes this test's writes, not rows committed earlier by another test class.
@SpringBootTest
@Transactional
class CourseRepositoryTest extends MySqlTestBase {

    // Category names are unique in MySQL. Give each test its own names.
    private final String javaName = "Java-" + UUID.randomUUID();
    private final String cloudName = "Cloud-" + UUID.randomUUID();

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private CourseRepository courses;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void savesCategoryWithUuidAndCommonColumns() {
        Category saved = categories.saveAndFlush(new Category(javaName, "Core Java courses"));
        clearCache();

        Category found = categories.findByName(javaName).orElseThrow();

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getDescription()).isEqualTo("Core Java courses");
        assertThat(found.getCreatedBy()).isEqualTo("system");
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isEqualTo(found.getCreatedAt());
        assertThat(found.getVersion()).isZero();
    }

    @Test
    void savesCourseWithEveryField() {
        Category cloud = categories.save(new Category(cloudName, null));
        UUID trainerId = UUID.randomUUID();
        LocalDateTime publishedAt = LocalDateTime.of(2026, 12, 1, 9, 30);
        Course course = new Course("Intro to AWS", "Learn the basics");
        course.setCategory(cloud);
        course.setTrainerId(trainerId);
        course.setLevel(CourseLevel.BEGINNER);
        // Step 9: status can only change through publish()/archive(), which check the rules.
        course.publish(publishedAt);
        UUID id = courses.saveAndFlush(course).getId();
        clearCache();

        Course found = courses.findById(id).orElseThrow();

        assertThat(found.getTitle()).isEqualTo("Intro to AWS");
        assertThat(found.getDescription()).isEqualTo("Learn the basics");
        assertThat(found.getCategory().getName()).isEqualTo(cloudName);
        assertThat(found.getTrainerId()).isEqualTo(trainerId);
        assertThat(found.getLevel()).isEqualTo(CourseLevel.BEGINNER);
        assertThat(found.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(found.getPublishedAt()).isEqualTo(publishedAt);
    }

    @Test
    void newCourseStartsAsDraftWithoutOptionalFields() {
        UUID id = courses.saveAndFlush(new Course("Draft", "Not ready yet")).getId();
        clearCache();

        Course found = courses.findById(id).orElseThrow();

        // P2 rule: a DRAFT may have no category, trainer or level yet.
        assertThat(found.getStatus()).isEqualTo(CourseStatus.DRAFT);
        assertThat(found.getCategory()).isNull();
        assertThat(found.getTrainerId()).isNull();
        assertThat(found.getLevel()).isNull();
        assertThat(found.getPublishedAt()).isNull();
    }

    @Test
    void updatingACourseIncreasesItsVersion() {
        Course course = courses.saveAndFlush(new Course("Old title", "Text"));

        course.setTitle("New title");
        courses.saveAndFlush(course);
        clearCache();

        Course found = courses.findById(course.getId()).orElseThrow();
        assertThat(found.getTitle()).isEqualTo("New title");
        assertThat(found.getVersion()).isEqualTo(1L);
        assertThat(found.getUpdatedAt()).isAfterOrEqualTo(found.getCreatedAt());
    }

    @Test
    void staleCopyCannotOverwriteANewerChange() {
        // Decision B8: optimistic locking with the version column instead of P2's row lock.
        Course course = courses.saveAndFlush(new Course("Title", "Text"));
        // Someone else saves the same course first: the row's version moves from 0 to 1.
        jdbc.update("UPDATE courses SET title = 'Theirs', version = version + 1 WHERE id = ?",
                course.getId().toString());

        course.setTitle("Mine");

        // Our copy still says version 0, so Hibernate refuses to overwrite their change.
        // Later the API will answer this with 409 CONCURRENT_UPDATE.
        assertThatThrownBy(() -> courses.saveAndFlush(course))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void findsOnlyTheTrainersCourses() {
        UUID mine = UUID.randomUUID();
        courses.save(courseFor(mine, "Mine 1"));
        courses.save(courseFor(mine, "Mine 2"));
        courses.save(courseFor(UUID.randomUUID(), "Someone else's"));
        courses.flush();

        List<Course> found = courses.findByTrainerId(mine);

        assertThat(found).extracting(Course::getTitle).containsExactlyInAnyOrder("Mine 1", "Mine 2");
    }

    @Test
    void findsPublishedCoursesInACategoryOnePageAtATime() {
        Category java = categories.save(new Category(javaName, null));
        Category cloud = categories.save(new Category(cloudName, null));
        courses.save(published(java, "Java 1"));
        courses.save(published(java, "Java 2"));
        courses.save(published(java, "Java 3"));
        courses.save(published(cloud, "Cloud 1"));
        Course draft = new Course("Java draft", "Text");
        draft.setCategory(java);
        courses.save(draft);
        courses.flush();

        Page<Course> page = courses.findByStatusAndCategory_Id(
                CourseStatus.PUBLISHED, java.getId(), PageRequest.of(0, 2));

        // 3 published Java courses: the first page holds 2 of them.
        // The Cloud course and the Java DRAFT are not counted.
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).hasSize(2);
    }

    // ----- helpers -----

    // Sends pending SQL and forgets cached objects, so the next read really comes from MySQL.
    private void clearCache() {
        entityManager.flush();
        entityManager.clear();
    }

    private static Course courseFor(UUID trainerId, String title) {
        Course course = new Course(title, "Text");
        course.setTrainerId(trainerId);
        return course;
    }

    private static Course published(Category category, String title) {
        Course course = new Course(title, "Text");
        course.setCategory(category);
        // publish() needs a category AND a trainer (COURSE_NOT_READY otherwise).
        course.setTrainerId(UUID.randomUUID());
        course.publish(LocalDateTime.of(2026, 12, 1, 9, 0));
        return course;
    }
}
