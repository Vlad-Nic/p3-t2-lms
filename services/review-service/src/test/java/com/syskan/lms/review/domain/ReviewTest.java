package com.syskan.lms.review.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReviewTest {

    private final UUID enrollmentId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID learnerId = UUID.randomUUID();

    @Test
    void newReviewIsVisibleWithItsOwnIdAndLearnerAsCreator() {
        Review review = new Review(enrollmentId, courseId, learnerId, 4, "Clear and well paced");

        assertThat(review.getId()).isNotNull();
        assertThat(review.getEnrollmentId()).isEqualTo(enrollmentId);
        assertThat(review.getCourseId()).isEqualTo(courseId);
        assertThat(review.getLearnerId()).isEqualTo(learnerId);
        assertThat(review.getRating()).isEqualTo(4);
        assertThat(review.getComment()).isEqualTo("Clear and well paced");
        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.VISIBLE);
        assertThat(review.getCreatedBy()).isEqualTo(learnerId.toString());
        assertThat(review.getModeratedBy()).isNull();
        assertThat(review.getModeratedAt()).isNull();
        assertThat(review.getCreatedAt()).isNull();
        assertThat(review.getUpdatedAt()).isNull();
        assertThat(review.getVersion()).isNull();
    }

    @Test
    void twoReviewsGetDifferentIds() {
        Review first = new Review(enrollmentId, courseId, learnerId, 5, null);
        Review second = new Review(UUID.randomUUID(), courseId, learnerId, 5, null);

        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    @Test
    void commentIsOptional() {
        Review review = new Review(enrollmentId, courseId, learnerId, 3, null);

        assertThat(review.getComment()).isNull();
    }

    @Test
    void ratingOfOneAndFiveAreAllowed() {
        assertThat(new Review(enrollmentId, courseId, learnerId, 1, null).getRating()).isEqualTo(1);
        assertThat(new Review(UUID.randomUUID(), courseId, learnerId, 5, null).getRating()).isEqualTo(5);
    }

    @Test
    void ratingOutsideOneToFiveIsRejected() {
        assertThatThrownBy(() -> new Review(enrollmentId, courseId, learnerId, 0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Rating must be between 1 and 5");
        assertThatThrownBy(() -> new Review(enrollmentId, courseId, learnerId, 6, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Review(enrollmentId, courseId, learnerId, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enrollmentCourseAndLearnerAreRequired() {
        assertThatThrownBy(() -> new Review(null, courseId, learnerId, 5, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("enrollmentId is required");
        assertThatThrownBy(() -> new Review(enrollmentId, null, learnerId, 5, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("courseId is required");
        assertThatThrownBy(() -> new Review(enrollmentId, courseId, null, 5, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("learnerId is required");
    }

    @Test
    void moderateRecordsStatusModeratorAndTime() {
        Review review = new Review(enrollmentId, courseId, learnerId, 2, "Too fast");
        UUID admin = UUID.randomUUID();
        Instant before = Instant.now().truncatedTo(ChronoUnit.MICROS);

        review.moderate(ReviewModerationStatus.HIDDEN, admin);

        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.HIDDEN);
        assertThat(review.getModeratedBy()).isEqualTo(admin);
        assertThat(review.getModeratedAt()).isBetween(before, Instant.now());
        assertThat(review.getModeratedAt().getNano() % 1000).isZero();
    }

    @Test
    void aHiddenReviewCanBeMadeVisibleAgain() {
        Review review = new Review(enrollmentId, courseId, learnerId, 2, null);
        UUID admin = UUID.randomUUID();
        review.moderate(ReviewModerationStatus.HIDDEN, admin);

        review.moderate(ReviewModerationStatus.VISIBLE, admin);

        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.VISIBLE);
    }

    @Test
    void moderateNeedsStatusAndModerator() {
        Review review = new Review(enrollmentId, courseId, learnerId, 5, null);

        assertThatThrownBy(() -> review.moderate(null, UUID.randomUUID()))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("status is required");
        assertThatThrownBy(() -> review.moderate(ReviewModerationStatus.HIDDEN, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("moderator is required");
    }
}
