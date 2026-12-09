package com.revature.p2.team.lms.course.repository;

import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.model.Course;
import com.revature.p2.team.lms.course.model.CourseObjective;
import com.revature.p2.team.lms.course.model.CoursePrerequisite;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Saves and reads real rows through JPA on H2 (MySQL mode), after Flyway has
// run V1-V10.
// - ddl-auto=validate makes Hibernate compare every entity with the V10 tables
//   at startup. A wrong column name or type stops the test context.
// - replace = NONE keeps application-test.yml's H2 MySQL-mode database instead
//   of a plain H2 database that can't run the MySQL migrations.
// - Each test runs in a transaction that is rolled back, so tests don't affect each other.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class CourseRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseObjectiveRepository objectiveRepository;

    @Autowired
    private CoursePrerequisiteRepository prerequisiteRepository;

    // trainer_id has a foreign key to users (Module 1), so the test needs a real user row.
    private Long insertUser(String email) {
        jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, 'hash', 'Test', 'Trainer')",
                email);
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    // Saves a course, then clears the JPA cache so the next read really comes from the database.
    private Course saveCourse(String title, CourseStatus status, Category category, Long trainerId) {
        Course course = new Course(title, title + " description");
        course.setStatus(status);
        course.setCategory(category);
        course.setTrainerId(trainerId);
        return entityManager.persistFlushFind(course);
    }

    @Test
    void savesCourseWithCategoryTrainerAndAuditColumns() {
        Category java = entityManager.persist(new Category("Java", "Backend"));
        Long trainerId = insertUser("trainer1@lms.test");

        Course saved = saveCourse("Java Basics", CourseStatus.DRAFT, java, trainerId);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCategory().getName()).isEqualTo("Java");
        assertThat(saved.getTrainerId()).isEqualTo(trainerId);
        assertThat(saved.getStatus()).isEqualTo(CourseStatus.DRAFT);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo("system");
    }

    @Test
    void catalogueQueryReturnsOnlyActiveCoursesWithTheRequestedStatus() {
        saveCourse("Published", CourseStatus.PUBLISHED, null, null);
        saveCourse("Draft", CourseStatus.DRAFT, null, null);
        Course hidden = saveCourse("Deleted", CourseStatus.PUBLISHED, null, null);
        hidden.deactivate();
        entityManager.flush();

        Page<Course> page = courseRepository.findByStatusAndActiveTrue(CourseStatus.PUBLISHED, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Course::getTitle).containsExactly("Published");
        // Step 15: the active count includes every status but skips the deactivated course.
        assertThat(courseRepository.countByActiveTrue()).isEqualTo(2);
    }

    @Test
    void findsATrainersActiveCoursesAndCountsCoursesInACategory() {
        Category cloud = entityManager.persist(new Category("Cloud", null));
        Long trainerId = insertUser("trainer2@lms.test");
        saveCourse("AWS", CourseStatus.DRAFT, cloud, trainerId);
        saveCourse("Azure", CourseStatus.PUBLISHED, cloud, trainerId);

        assertThat(courseRepository.findByTrainerIdAndActiveTrue(trainerId)).hasSize(2);
        assertThat(courseRepository.countByCategory_IdAndActiveTrue(cloud.getId())).isEqualTo(2);
    }

    @Test
    void objectivesComeBackInPositionOrderWithoutInactiveOnes() {
        Course course = saveCourse("Java", CourseStatus.DRAFT, null, null);
        entityManager.persist(new CourseObjective(course, 2, "Second"));
        entityManager.persist(new CourseObjective(course, 1, "First"));
        CourseObjective removed = entityManager.persist(new CourseObjective(course, 3, "Removed"));
        removed.deactivate();
        entityManager.flush();
        entityManager.clear();

        List<CourseObjective> objectives =
                objectiveRepository.findByCourse_IdAndActiveTrueOrderByPositionAsc(course.getId());

        assertThat(objectives).extracting(CourseObjective::getText).containsExactly("First", "Second");
    }

    @Test
    void prerequisiteLinksCanBeListedAndFoundAgainAfterSoftDelete() {
        Course spring = saveCourse("Spring", CourseStatus.DRAFT, null, null);
        Course java = saveCourse("Java", CourseStatus.PUBLISHED, null, null);
        CoursePrerequisite link = entityManager.persist(new CoursePrerequisite(spring, java));
        entityManager.flush();

        assertThat(prerequisiteRepository.findByCourse_IdAndActiveTrue(spring.getId()))
                .extracting(p -> p.getPrerequisiteCourse().getTitle())
                .containsExactly("Java");

        link.deactivate();
        entityManager.flush();

        // Hidden from the active list, but still findable so the service can reactivate it.
        assertThat(prerequisiteRepository.findByCourse_IdAndActiveTrue(spring.getId())).isEmpty();
        assertThat(prerequisiteRepository.findByCourse_IdAndPrerequisiteCourse_Id(spring.getId(), java.getId()))
                .isPresent();
    }
}
