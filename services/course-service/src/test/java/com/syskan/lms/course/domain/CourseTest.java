package com.syskan.lms.course.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

// Plain unit tests (no Spring, no database): the lifecycle rules live in the Course class itself,
// so no caller can skip them (review request: publish()/archive() instead of a public setStatus()).
class CourseTest {
    @Test
    void lifecycleCannotBeBypassedWithPublicSetters() {
        assertThat(Course.class.getMethods()).extracting(java.lang.reflect.Method::getName)
                .doesNotContain("setStatus", "setPublishedAt");
    }

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 10, 0);

    @Test
    void readyDraftCanBePublished() {
        Course course = readyDraft();

        course.publish(NOW);

        assertThat(course.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(course.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void draftWithoutCategoryCannotBePublished() {
        Course course = new Course("Title", "Text");
        course.setTrainerId(UUID.randomUUID());

        assertThatThrownBy(() -> course.publish(NOW))
                .isInstanceOf(CourseNotReadyException.class)
                .hasMessageContaining("a category")
                .extracting("code").isEqualTo("COURSE_NOT_READY");
        assertThat(course.getStatus()).isEqualTo(CourseStatus.DRAFT);
    }

    @Test
    void draftWithoutTrainerCannotBePublished() {
        Course course = new Course("Title", "Text");
        course.setCategory(new Category("Java", null));

        assertThatThrownBy(() -> course.publish(NOW))
                .isInstanceOf(CourseNotReadyException.class)
                .hasMessageContaining("a trainer");
    }

    @Test
    void publishedCourseCannotBePublishedAgain() {
        Course course = readyDraft();
        course.publish(NOW);

        assertThatThrownBy(() -> course.publish(NOW.plusDays(1)))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessage("A PUBLISHED course cannot move to PUBLISHED")
                .extracting("code").isEqualTo("INVALID_STATUS");
        // The first publish date is kept.
        assertThat(course.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void publishedCourseCanBeArchived() {
        Course course = readyDraft();
        course.publish(NOW);

        course.archive();

        assertThat(course.getStatus()).isEqualTo(CourseStatus.ARCHIVED);
    }

    @Test
    void draftCannotBeArchived() {
        Course course = readyDraft();

        assertThatThrownBy(course::archive)
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessage("A DRAFT course cannot move to ARCHIVED");
    }

    @Test
    void archivedCourseCannotBePublished() {
        Course course = readyDraft();
        course.publish(NOW);
        course.archive();

        assertThatThrownBy(() -> course.publish(NOW))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    private static Course readyDraft() {
        Course course = new Course("Title", "Text");
        course.setCategory(new Category("Java", null));
        course.setTrainerId(UUID.randomUUID());
        return course;
    }
}
