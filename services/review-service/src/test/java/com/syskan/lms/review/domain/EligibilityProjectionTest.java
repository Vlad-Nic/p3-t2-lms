package com.syskan.lms.review.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EligibilityProjectionTest {

    private final UUID enrollmentId = UUID.randomUUID();
    private final UUID learnerId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final Instant completedAt = Instant.parse("2026-12-10T15:00:00Z");

    @Test
    void newProjectionHoldsTheCompletedEnrollment() {
        EligibilityProjection projection = new EligibilityProjection(enrollmentId, learnerId, courseId, completedAt);

        assertThat(projection.getId()).isNotNull();
        assertThat(projection.getEnrollmentId()).isEqualTo(enrollmentId);
        assertThat(projection.getLearnerId()).isEqualTo(learnerId);
        assertThat(projection.getCourseId()).isEqualTo(courseId);
        assertThat(projection.getCompletedAt()).isEqualTo(completedAt);
        assertThat(projection.getCreatedBy()).isEqualTo("system");
        assertThat(projection.getCreatedAt()).isNull();
        assertThat(projection.getUpdatedAt()).isNull();
        assertThat(projection.getVersion()).isNull();
    }

    @Test
    void isOwnedByOnlyTheEnrolledLearner() {
        EligibilityProjection projection = new EligibilityProjection(enrollmentId, learnerId, courseId, completedAt);

        assertThat(projection.isOwnedBy(learnerId)).isTrue();
        assertThat(projection.isOwnedBy(UUID.randomUUID())).isFalse();
    }

    @Test
    void allFieldsAreRequired() {
        assertThatThrownBy(() -> new EligibilityProjection(null, learnerId, courseId, completedAt))
                .isInstanceOf(NullPointerException.class).hasMessage("enrollmentId is required");
        assertThatThrownBy(() -> new EligibilityProjection(enrollmentId, null, courseId, completedAt))
                .isInstanceOf(NullPointerException.class).hasMessage("learnerId is required");
        assertThatThrownBy(() -> new EligibilityProjection(enrollmentId, learnerId, null, completedAt))
                .isInstanceOf(NullPointerException.class).hasMessage("courseId is required");
        assertThatThrownBy(() -> new EligibilityProjection(enrollmentId, learnerId, courseId, null))
                .isInstanceOf(NullPointerException.class).hasMessage("completedAt is required");
    }
}
