package com.syskan.lms.review.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.syskan.lms.review.common.ApiException;
import com.syskan.lms.review.domain.EligibilityProjection;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import com.syskan.lms.review.infrastructure.EligibilityProjectionRepository;
import com.syskan.lms.review.infrastructure.ReviewRepository;
import com.syskan.lms.review.messaging.ReviewEventOutbox;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviews;

    @Mock
    private EligibilityProjectionRepository eligibility;

    @Mock
    private ReviewEventOutbox events;

    private ReviewService service;

    private final UUID enrollmentId = UUID.randomUUID();
    private final UUID learnerId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new ReviewService(reviews, eligibility, events);
    }

    @Test
    void createReviewUsesTheProjectionsCourseAndLearner() {
        when(eligibility.findByEnrollmentId(enrollmentId)).thenReturn(Optional.of(projection()));
        when(reviews.existsByEnrollmentId(enrollmentId)).thenReturn(false);
        when(reviews.saveAndFlush(any(Review.class))).thenAnswer(call -> call.getArgument(0));

        Review created = service.createReview(enrollmentId, learnerId, 5, "Great course");

        assertThat(created.getEnrollmentId()).isEqualTo(enrollmentId);
        assertThat(created.getCourseId()).isEqualTo(courseId);
        assertThat(created.getLearnerId()).isEqualTo(learnerId);
        assertThat(created.getRating()).isEqualTo(5);
        assertThat(created.getComment()).isEqualTo("Great course");
        assertThat(created.getModerationStatus()).isEqualTo(ReviewModerationStatus.VISIBLE);
        verify(events).recordReviewCreated(created);
    }

    @Test
    void createReviewWithoutEligibilityIsForbidden() {
        when(eligibility.findByEnrollmentId(enrollmentId)).thenReturn(Optional.empty());

        assertApiError(() -> service.createReview(enrollmentId, learnerId, 5, null),
                HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED");
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void createReviewForSomeoneElsesEnrollmentIsForbidden() {
        when(eligibility.findByEnrollmentId(enrollmentId)).thenReturn(Optional.of(projection()));

        assertApiError(() -> service.createReview(enrollmentId, UUID.randomUUID(), 5, null),
                HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED");
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void secondReviewForTheSameEnrollmentIsAConflict() {
        when(eligibility.findByEnrollmentId(enrollmentId)).thenReturn(Optional.of(projection()));
        when(reviews.existsByEnrollmentId(enrollmentId)).thenReturn(true);

        assertApiError(() -> service.createReview(enrollmentId, learnerId, 5, null),
                HttpStatus.CONFLICT, "REVIEW_DUPLICATE");
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void duplicateCaughtByTheDatabaseIsAlsoAConflict() {
        when(eligibility.findByEnrollmentId(enrollmentId)).thenReturn(Optional.of(projection()));
        when(reviews.existsByEnrollmentId(enrollmentId)).thenReturn(false);
        when(reviews.saveAndFlush(any(Review.class))).thenThrow(new DataIntegrityViolationException("uk_reviews_enrollment"));

        assertApiError(() -> service.createReview(enrollmentId, learnerId, 5, null),
                HttpStatus.CONFLICT, "REVIEW_DUPLICATE");
        verify(events, never()).recordReviewCreated(any());
    }

    @Test
    void getMyReviewReturnsTheLearnersReview() {
        Review review = review();
        when(reviews.findByEnrollmentId(enrollmentId)).thenReturn(Optional.of(review));

        assertThat(service.getMyReview(enrollmentId, learnerId)).isSameAs(review);
    }

    @Test
    void getMyReviewWhenThereIsNoneIsNotFound() {
        when(reviews.findByEnrollmentId(enrollmentId)).thenReturn(Optional.empty());

        assertApiError(() -> service.getMyReview(enrollmentId, learnerId), HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
    }

    @Test
    void getMyReviewForAnotherLearnerIsForbidden() {
        when(reviews.findByEnrollmentId(enrollmentId)).thenReturn(Optional.of(review()));

        assertApiError(() -> service.getMyReview(enrollmentId, UUID.randomUUID()),
                HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED");
    }

    @Test
    void courseReviewsAreTheVisibleOnes() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Review> page = new PageImpl<>(List.of(review()));
        when(reviews.findAllByCourseIdAndModerationStatus(courseId, ReviewModerationStatus.VISIBLE, pageable))
                .thenReturn(page);

        assertThat(service.getCourseReviews(courseId, pageable)).isSameAs(page);
    }

    @Test
    void courseRatingAveragesVisibleReviews() {
        when(reviews.averageRating(courseId, ReviewModerationStatus.VISIBLE)).thenReturn(4.5);
        when(reviews.countByCourseIdAndModerationStatus(courseId, ReviewModerationStatus.VISIBLE)).thenReturn(2L);

        assertThat(service.getCourseRating(courseId)).isEqualTo(new RatingSummary(courseId, 4.5, 2));
    }

    @Test
    void courseWithNoReviewsRatesZero() {
        when(reviews.averageRating(courseId, ReviewModerationStatus.VISIBLE)).thenReturn(null);
        when(reviews.countByCourseIdAndModerationStatus(courseId, ReviewModerationStatus.VISIBLE)).thenReturn(0L);

        assertThat(service.getCourseRating(courseId)).isEqualTo(new RatingSummary(courseId, 0.0, 0));
    }

    @Test
    void moderationListWithoutAStatusReturnsEveryReview() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Review> page = new PageImpl<>(List.of(review()));
        when(reviews.findAll(pageable)).thenReturn(page);

        assertThat(service.getReviewsForModeration(null, pageable)).isSameAs(page);
    }

    @Test
    void moderationListCanBeLimitedToOneStatus() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Review> page = new PageImpl<>(List.of(review()));
        when(reviews.findAllByModerationStatus(ReviewModerationStatus.HIDDEN, pageable)).thenReturn(page);

        assertThat(service.getReviewsForModeration(ReviewModerationStatus.HIDDEN, pageable)).isSameAs(page);
    }

    @Test
    void moderateReviewHidesItAndRecordsTheAdmin() {
        Review review = review();
        UUID admin = UUID.randomUUID();
        when(reviews.findById(review.getId())).thenReturn(Optional.of(review));
        when(reviews.save(review)).thenReturn(review);

        Review moderated = service.moderateReview(review.getId(), ReviewModerationStatus.HIDDEN, admin);

        assertThat(moderated.getModerationStatus()).isEqualTo(ReviewModerationStatus.HIDDEN);
        assertThat(moderated.getModeratedBy()).isEqualTo(admin);
    }

    @Test
    void moderatingAnUnknownReviewIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(reviews.findById(unknown)).thenReturn(Optional.empty());

        assertApiError(() -> service.moderateReview(unknown, ReviewModerationStatus.HIDDEN, UUID.randomUUID()),
                HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
    }

    private EligibilityProjection projection() {
        return new EligibilityProjection(enrollmentId, learnerId, courseId, Instant.now());
    }

    private Review review() {
        return new Review(enrollmentId, courseId, learnerId, 4, "Solid");
    }

    private static void assertApiError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call,
            HttpStatus status, String code) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(status);
                    assertThat(e.getCode()).isEqualTo(code);
                });
    }
}
