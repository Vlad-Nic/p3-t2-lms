package com.syskan.lms.course.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// TDD: these tests were written first. They describe the course lifecycle (FR-007):
// DRAFT -> PUBLISHED -> ARCHIVED, and nothing else.
class CourseStatusTest {

    @Test
    void draftCanBePublished() {
        assertThat(CourseStatus.DRAFT.canMoveTo(CourseStatus.PUBLISHED)).isTrue();
    }

    @Test
    void publishedCanBeArchived() {
        assertThat(CourseStatus.PUBLISHED.canMoveTo(CourseStatus.ARCHIVED)).isTrue();
    }

    @Test
    void draftCannotBeArchived() {
        // P2 rule kept: only a PUBLISHED course can be archived.
        assertThat(CourseStatus.DRAFT.canMoveTo(CourseStatus.ARCHIVED)).isFalse();
    }

    @Test
    void publishedCannotBePublishedAgain() {
        assertThat(CourseStatus.PUBLISHED.canMoveTo(CourseStatus.PUBLISHED)).isFalse();
    }

    @Test
    void archivedIsFinal() {
        // An archived course never comes back.
        for (CourseStatus next : CourseStatus.values()) {
            assertThat(CourseStatus.ARCHIVED.canMoveTo(next)).isFalse();
        }
    }

    @Test
    void nothingMovesBackToDraft() {
        for (CourseStatus from : CourseStatus.values()) {
            assertThat(from.canMoveTo(CourseStatus.DRAFT)).isFalse();
        }
    }
}
