package com.revature.p2.team.lms.course.model;

import com.revature.p2.team.lms.course.enums.CourseStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// Plain unit tests (no database) for the four course entities and the shared
// audit/soft-delete behaviour in AuditedEntity.
class CourseModelTest {

    @Test
    void newCourseStartsAsActiveDraftOwnedBySystem() {
        Course course = new Course("Java Basics", "Intro course");

        assertThat(course.getId()).isNull();
        assertThat(course.getTitle()).isEqualTo("Java Basics");
        assertThat(course.getDescription()).isEqualTo("Intro course");
        assertThat(course.getStatus()).isEqualTo(CourseStatus.DRAFT);
        assertThat(course.isActive()).isTrue();
        assertThat(course.getCategory()).isNull();
        assertThat(course.getTrainerId()).isNull();
        assertThat(course.getCreatedBy()).isEqualTo("system");
        assertThat(course.getModifiedBy()).isEqualTo("system");
    }

    @Test
    void courseSettersChangeEveryEditableField() {
        Course course = new Course("Old", "Old text");
        Category category = new Category("Java", null);

        course.setTitle("New");
        course.setDescription("New text");
        course.setCategory(category);
        course.setTrainerId(7L);
        course.setStatus(CourseStatus.PUBLISHED);

        assertThat(course.getTitle()).isEqualTo("New");
        assertThat(course.getDescription()).isEqualTo("New text");
        assertThat(course.getCategory()).isSameAs(category);
        assertThat(course.getTrainerId()).isEqualTo(7L);
        assertThat(course.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
    }

    @Test
    void categoryStoresNameAndDescription() {
        Category category = new Category("Java", "Backend");

        category.setName("Cloud");
        category.setDescription("AWS");

        assertThat(category.getName()).isEqualTo("Cloud");
        assertThat(category.getDescription()).isEqualTo("AWS");
    }

    @Test
    void objectiveKeepsCourseAndCanBeReorderedAndEdited() {
        Course course = new Course("Java", "Intro");
        CourseObjective objective = new CourseObjective(course, 1, "Write a class");

        objective.setPosition(2);
        objective.setText("Write two classes");

        assertThat(objective.getCourse()).isSameAs(course);
        assertThat(objective.getPosition()).isEqualTo(2);
        assertThat(objective.getText()).isEqualTo("Write two classes");
    }

    @Test
    void prerequisiteLinksTwoCourses() {
        Course advanced = new Course("Spring", "Advanced");
        Course basics = new Course("Java", "Basics");

        CoursePrerequisite link = new CoursePrerequisite(advanced, basics);

        assertThat(link.getCourse()).isSameAs(advanced);
        assertThat(link.getPrerequisiteCourse()).isSameAs(basics);
    }

    @Test
    void softDeleteAndRestoreOnlyChangeTheActiveFlag() {
        Category category = new Category("Java", null);

        category.deactivate();
        assertThat(category.isActive()).isFalse();

        category.reactivate();
        assertThat(category.isActive()).isTrue();
    }

    @Test
    void newRowRecordsSameUserAsCreatorAndModifier() {
        Course course = new Course("Java", "Intro");

        course.recordChangeBy("trainer@lms.com");

        assertThat(course.getCreatedBy()).isEqualTo("trainer@lms.com");
        assertThat(course.getModifiedBy()).isEqualTo("trainer@lms.com");
    }

    @Test
    void lifecycleCallbacksSetTimestamps() {
        Course course = new Course("Java", "Intro");

        // JPA calls these automatically; the test calls them directly.
        course.onCreate();
        assertThat(course.getCreatedAt()).isNotNull();
        assertThat(course.getModifiedAt()).isEqualTo(course.getCreatedAt());

        course.onUpdate();
        assertThat(course.getModifiedAt()).isAfterOrEqualTo(course.getCreatedAt());
    }
}
