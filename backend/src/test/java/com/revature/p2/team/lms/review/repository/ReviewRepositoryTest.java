package com.revature.p2.team.lms.review.repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;
import com.revature.p2.team.lms.review.model.Review;

import jakarta.persistence.EntityManager;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReviewRepositoryTest {

    private static final Long COURSE_ID = 10L;
    private static final Long OTHER_COURSE_ID = 20L;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private Long learnerId;

    private final Map<Long, Long> enrollments = new HashMap<>();

    @BeforeEach
    void setUp() {
        jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, first_name, last_name) VALUES (?, ?, ?, ?)",
                "testlearner@example.com", "password", "Test", "Learner");
        learnerId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?", Long.class, "testlearner@example.com");
    }

    private Long enrollment(long number) {
        return enrollments.computeIfAbsent(number, n -> {
            jdbcTemplate.update(
                    "INSERT INTO enrollment (learner_id, course_id, status) VALUES (?, ?, ?)",
                    learnerId, 1000 + n, "COMPLETED");
            return jdbcTemplate.queryForObject(
                    "SELECT id FROM enrollment WHERE learner_id = ? AND course_id = ?", Long.class, learnerId, 1000 + n);
        });
    }

    private Review saveReview(long enrollmentNumber, Long courseId, int rating, ReviewModerationStatus status) {
        Long enrollmentId = enrollment(enrollmentNumber);
        Review review = new Review(enrollmentId, courseId, learnerId, rating, "Review for enrollment " + enrollmentId);
        if (status != ReviewModerationStatus.WAITING) {
            review.moderate(status, "admin");
        }
        return reviewRepository.saveAndFlush(review);
    }

    private void setCreatedAt(Long reviewId, String timestamp) {
        jdbcTemplate.update("UPDATE reviews SET created_at = ? WHERE id = ?", timestamp, reviewId);
    }

    @Test
    void savesNewReviewAsWaitingWithAuditFields() {
        Review saved = reviewRepository.saveAndFlush(new Review(enrollment(1), COURSE_ID, learnerId, 5, "Great course"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getModerationStatus()).isEqualTo(ReviewModerationStatus.WAITING);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getModifiedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo(learnerId.toString());
        assertThat(saved.getModifiedBy()).isEqualTo(learnerId.toString());
        assertThat(saved.getModeratedBy()).isNull();
        assertThat(saved.isActive()).isTrue();
    }

    @Test
    void existsByEnrollmentIdFindsOnlySavedEnrollment() {
        saveReview(1L, COURSE_ID, 4, ReviewModerationStatus.WAITING);

        assertThat(reviewRepository.existsByEnrollmentId(enrollment(1))).isTrue();
        assertThat(reviewRepository.existsByEnrollmentId(enrollment(2))).isFalse();
    }

    @Test
    void rejectsSecondReviewForSameEnrollment() {
        saveReview(1L, COURSE_ID, 4, ReviewModerationStatus.WAITING);

        assertThatThrownBy(() -> saveReview(1L, COURSE_ID, 2, ReviewModerationStatus.WAITING))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void constructorRejectsRatingOutsideOneToFive() {
        assertThatThrownBy(() -> new Review(1L, COURSE_ID, learnerId, 6, "Too high"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 1 and 5");
        assertThatThrownBy(() -> new Review(1L, COURSE_ID, learnerId, 0, "Too low"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Review(1L, COURSE_ID, learnerId, null, "Missing"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructorRejectsMissingIds() {
        assertThatThrownBy(() -> new Review(null, COURSE_ID, learnerId, 4, "x"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("enrollmentId");
        assertThatThrownBy(() -> new Review(1L, null, learnerId, 4, "x"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("courseId");
        assertThatThrownBy(() -> new Review(1L, COURSE_ID, null, 4, "x"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("learnerId");
    }

    @Test
    void databaseRejectsRatingOutsideOneToFive() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO reviews (enrollment_id, course_id, learner_id, rating) VALUES (?, ?, ?, ?)",
                enrollment(1), COURSE_ID, learnerId, 6))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsLearnerThatDoesNotExist() {
        Review review = new Review(enrollment(1), COURSE_ID, learnerId + 999, 4, "Unknown learner");

        assertThatThrownBy(() -> reviewRepository.saveAndFlush(review))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void moderateRecordsStatusAndModerator() {
        Review saved = saveReview(1L, COURSE_ID, 3, ReviewModerationStatus.WAITING);

        saved.moderate(ReviewModerationStatus.HIDDEN, "admin");
        Review updated = reviewRepository.saveAndFlush(saved);

        assertThat(updated.getModerationStatus()).isEqualTo(ReviewModerationStatus.HIDDEN);
        assertThat(updated.getModeratedBy()).isEqualTo("admin");
        assertThat(updated.getModifiedBy()).isEqualTo("admin");
        assertThat(updated.getCreatedBy()).isEqualTo(learnerId.toString());
    }

    @Test
    void coursePageReturnsOnlyPublishedReviewsForThatCourseNewestFirst() {
        Review older = saveReview(1L, COURSE_ID, 5, ReviewModerationStatus.PUBLISHED);
        Review newer = saveReview(2L, COURSE_ID, 3, ReviewModerationStatus.PUBLISHED);
        saveReview(3L, COURSE_ID, 1, ReviewModerationStatus.WAITING);
        saveReview(4L, COURSE_ID, 2, ReviewModerationStatus.HIDDEN);
        saveReview(5L, OTHER_COURSE_ID, 4, ReviewModerationStatus.PUBLISHED);
        setCreatedAt(older.getId(), "2026-01-01 10:00:00");
        setCreatedAt(newer.getId(), "2026-01-02 10:00:00");
        entityManager.clear();

        List<Review> reviews = reviewRepository
                .findAllByCourseIdAndModerationStatusAndActiveTrueOrderByCreatedAtDesc(COURSE_ID, ReviewModerationStatus.PUBLISHED);

        assertThat(reviews).extracting(Review::getEnrollmentId).containsExactly(enrollment(2), enrollment(1));
    }

    @Test
    void moderationQueueReturnsWaitingReviewsAcrossCoursesOldestFirst() {
        Review newer = saveReview(1L, COURSE_ID, 4, ReviewModerationStatus.WAITING);
        Review older = saveReview(2L, OTHER_COURSE_ID, 2, ReviewModerationStatus.WAITING);
        saveReview(3L, COURSE_ID, 5, ReviewModerationStatus.PUBLISHED);
        setCreatedAt(older.getId(), "2026-01-01 10:00:00");
        setCreatedAt(newer.getId(), "2026-01-02 10:00:00");
        entityManager.clear();

        List<Review> queue = reviewRepository.findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING);

        assertThat(queue).extracting(Review::getEnrollmentId).containsExactly(enrollment(2), enrollment(1));
    }

    @Test
    void countsPublishedReviewsForCourse() {
        saveReview(1L, COURSE_ID, 5, ReviewModerationStatus.PUBLISHED);
        saveReview(2L, COURSE_ID, 4, ReviewModerationStatus.PUBLISHED);
        saveReview(3L, COURSE_ID, 1, ReviewModerationStatus.WAITING);
        saveReview(4L, OTHER_COURSE_ID, 3, ReviewModerationStatus.PUBLISHED);

        assertThat(reviewRepository.countByCourseIdAndModerationStatusAndActiveTrue(COURSE_ID, ReviewModerationStatus.PUBLISHED)).isEqualTo(2);
    }

    @Test
    void deactivatedReviewsAreExcludedButStillBlockDuplicates() {
        Review kept = saveReview(1L, COURSE_ID, 5, ReviewModerationStatus.PUBLISHED);
        Review removed = saveReview(2L, COURSE_ID, 4, ReviewModerationStatus.PUBLISHED);
        saveReview(3L, COURSE_ID, 2, ReviewModerationStatus.WAITING).deactivate("admin");
        removed.deactivate("admin");
        reviewRepository.flush();

        assertThat(removed.isActive()).isFalse();
        assertThat(removed.getModifiedBy()).isEqualTo("admin");
        assertThat(reviewRepository
                .findAllByCourseIdAndModerationStatusAndActiveTrueOrderByCreatedAtDesc(COURSE_ID, ReviewModerationStatus.PUBLISHED))
                .extracting(Review::getId).containsExactly(kept.getId());
        assertThat(reviewRepository.findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING))
                .isEmpty();
        assertThat(reviewRepository.countByCourseIdAndModerationStatusAndActiveTrue(COURSE_ID, ReviewModerationStatus.PUBLISHED))
                .isEqualTo(1);
        assertThat(reviewRepository.existsByEnrollmentId(enrollment(2))).isTrue();
    }
}
