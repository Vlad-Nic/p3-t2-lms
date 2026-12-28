package com.syskan.lms.review.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import com.syskan.lms.review.support.MySqlTestBase;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class ReviewRepositoryTest extends MySqlTestBase {

    @Autowired
    private ReviewRepository reviews;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID courseId = UUID.randomUUID();
    private final UUID learnerId = UUID.randomUUID();

    @BeforeEach
    void emptyTables() {
        jdbc.update("DELETE FROM reviews");
        jdbc.update("DELETE FROM eligibility_projection");
    }

    @Test
    void savedReviewGetsTimestampsAndVersionFromTheDatabase() {
        Review saved = reviews.saveAndFlush(newReview(courseId, 5));

        Review found = reviews.findById(saved.getId()).orElseThrow();
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
        assertThat(found.getVersion()).isZero();
        assertThat(found.getModerationStatus()).isEqualTo(ReviewModerationStatus.VISIBLE);
        assertThat(found.getCreatedAt()).isEqualTo(saved.getCreatedAt());
        assertThat(found.getCreatedAt().getNano() % 1000).isZero();
    }

    @Test
    void existsAndFindByEnrollmentId() {
        Review saved = reviews.saveAndFlush(newReview(courseId, 4));

        assertThat(reviews.existsByEnrollmentId(saved.getEnrollmentId())).isTrue();
        assertThat(reviews.existsByEnrollmentId(UUID.randomUUID())).isFalse();
        assertThat(reviews.findByEnrollmentId(saved.getEnrollmentId())).map(Review::getId).contains(saved.getId());
        assertThat(reviews.findByEnrollmentId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void secondReviewForTheSameEnrollmentIsRejected() {
        Review first = reviews.saveAndFlush(newReview(courseId, 4));
        Review duplicate = new Review(first.getEnrollmentId(), courseId, learnerId, 2, null);

        assertThatThrownBy(() -> reviews.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void reviewWithoutEligibilityIsRejected() {
        Review orphan = new Review(UUID.randomUUID(), courseId, learnerId, 5, null);

        assertThatThrownBy(() -> reviews.saveAndFlush(orphan)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void courseListingReturnsOnlyVisibleReviewsNewestFirst() {
        Review older = reviews.saveAndFlush(newReview(courseId, 3));
        Review newer = reviews.saveAndFlush(newReview(courseId, 5));
        Review hidden = reviews.saveAndFlush(newReview(courseId, 1));
        reviews.saveAndFlush(newReview(UUID.randomUUID(), 4));
        hidden.moderate(ReviewModerationStatus.HIDDEN, UUID.randomUUID());
        reviews.saveAndFlush(hidden);
        setCreatedAt(older, "2026-12-01T10:00:00Z");
        setCreatedAt(newer, "2026-12-02T10:00:00Z");

        Page<Review> page = reviews.findAllByCourseIdAndModerationStatus(
                courseId, ReviewModerationStatus.VISIBLE, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(page.getContent()).extracting(Review::getId).containsExactly(newer.getId(), older.getId());
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void courseListingIsPaged() {
        for (int i = 0; i < 3; i++) {
            reviews.saveAndFlush(newReview(courseId, 4));
        }

        Page<Review> first = reviews.findAllByCourseIdAndModerationStatus(
                courseId, ReviewModerationStatus.VISIBLE, PageRequest.of(0, 2));

        assertThat(first.getContent()).hasSize(2);
        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(first.getTotalPages()).isEqualTo(2);
    }

    @Test
    void moderationListingFiltersByStatusAcrossCourses() {
        reviews.saveAndFlush(newReview(courseId, 5));
        reviews.saveAndFlush(newReview(UUID.randomUUID(), 4));
        Review hidden = reviews.saveAndFlush(newReview(courseId, 1));
        hidden.moderate(ReviewModerationStatus.HIDDEN, UUID.randomUUID());
        reviews.saveAndFlush(hidden);

        Page<Review> hiddenPage = reviews.findAllByModerationStatus(ReviewModerationStatus.HIDDEN, PageRequest.of(0, 10));
        Page<Review> visiblePage = reviews.findAllByModerationStatus(ReviewModerationStatus.VISIBLE, PageRequest.of(0, 10));

        assertThat(hiddenPage.getContent()).extracting(Review::getId).containsExactly(hidden.getId());
        assertThat(visiblePage.getTotalElements()).isEqualTo(2);
    }

    @Test
    void ratingSummaryCountsAndAveragesVisibleReviewsOnly() {
        reviews.saveAndFlush(newReview(courseId, 5));
        reviews.saveAndFlush(newReview(courseId, 4));
        Review hidden = reviews.saveAndFlush(newReview(courseId, 1));
        hidden.moderate(ReviewModerationStatus.HIDDEN, UUID.randomUUID());
        reviews.saveAndFlush(hidden);

        assertThat(reviews.countByCourseIdAndModerationStatus(courseId, ReviewModerationStatus.VISIBLE)).isEqualTo(2);
        assertThat(reviews.averageRating(courseId, ReviewModerationStatus.VISIBLE)).isEqualTo(4.5);
    }

    @Test
    void unknownCourseHasNoReviewsAndNoAverage() {
        UUID unknown = UUID.randomUUID();

        assertThat(reviews.countByCourseIdAndModerationStatus(unknown, ReviewModerationStatus.VISIBLE)).isZero();
        assertThat(reviews.averageRating(unknown, ReviewModerationStatus.VISIBLE)).isNull();
        assertThat(reviews.findAllByCourseIdAndModerationStatus(unknown, ReviewModerationStatus.VISIBLE, PageRequest.of(0, 10)))
                .isEmpty();
    }

    @Test
    void moderationIncrementsVersion() {
        Review saved = reviews.saveAndFlush(newReview(courseId, 2));

        saved.moderate(ReviewModerationStatus.HIDDEN, UUID.randomUUID());
        Review updated = reviews.saveAndFlush(saved);

        assertThat(updated.getVersion()).isEqualTo(1);
        assertThat(reviews.findById(saved.getId()).orElseThrow().getModeratedAt()).isEqualTo(saved.getModeratedAt());
    }

    private Review newReview(UUID course, int rating) {
        UUID enrollmentId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO eligibility_projection (id, enrollment_id, learner_id, course_id, completed_at) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(), enrollmentId.toString(), learnerId.toString(), course.toString(),
                Timestamp.from(Instant.now()));
        return new Review(enrollmentId, course, learnerId, rating, null);
    }

    private void setCreatedAt(Review review, String instant) {
        jdbc.update("UPDATE reviews SET created_at = ? WHERE id = ?",
                Timestamp.from(Instant.parse(instant)), review.getId().toString());
    }
}
