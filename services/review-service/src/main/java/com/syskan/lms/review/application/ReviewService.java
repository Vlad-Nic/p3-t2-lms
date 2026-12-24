package com.syskan.lms.review.application;

import com.syskan.lms.review.common.ApiException;
import com.syskan.lms.review.domain.EligibilityProjection;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import com.syskan.lms.review.infrastructure.EligibilityProjectionRepository;
import com.syskan.lms.review.infrastructure.ReviewRepository;
import com.syskan.lms.review.messaging.ReviewEventOutbox;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private final ReviewRepository reviews;
    private final EligibilityProjectionRepository eligibility;
    private final ReviewEventOutbox events;

    public ReviewService(ReviewRepository reviews, EligibilityProjectionRepository eligibility,
            ReviewEventOutbox events) {
        this.reviews = reviews;
        this.eligibility = eligibility;
        this.events = events;
    }

    @Transactional
    public Review createReview(UUID enrollmentId, UUID callerId, int rating, String comment) {
        EligibilityProjection projection = eligibility.findByEnrollmentId(enrollmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED",
                        "Only a learner who completed this course can review it"));
        if (!projection.isOwnedBy(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED",
                    "Only the enrolled learner can review this course");
        }
        if (reviews.existsByEnrollmentId(enrollmentId)) {
            throw duplicateReview();
        }
        Review review = new Review(enrollmentId, projection.getCourseId(), projection.getLearnerId(), rating, comment);
        Review saved;
        try {
            saved = reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            throw duplicateReview();
        }
        events.recordReviewCreated(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public Review getMyReview(UUID enrollmentId, UUID callerId) {
        Review review = reviews.findByEnrollmentId(enrollmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND",
                        "Enrollment " + enrollmentId + " has no review"));
        if (!review.getLearnerId().equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED",
                    "Only the enrolled learner can see this review");
        }
        return review;
    }

    @Transactional(readOnly = true)
    public Page<Review> getCourseReviews(UUID courseId, Pageable pageable) {
        return reviews.findAllByCourseIdAndModerationStatus(courseId, ReviewModerationStatus.VISIBLE, pageable);
    }

    @Transactional(readOnly = true)
    public RatingSummary getCourseRating(UUID courseId) {
        Double average = reviews.averageRating(courseId, ReviewModerationStatus.VISIBLE);
        long count = reviews.countByCourseIdAndModerationStatus(courseId, ReviewModerationStatus.VISIBLE);
        return new RatingSummary(courseId, average == null ? 0.0 : average, count);
    }

    @Transactional(readOnly = true)
    public Page<Review> getReviewsForModeration(ReviewModerationStatus status, Pageable pageable) {
        return status == null ? reviews.findAll(pageable) : reviews.findAllByModerationStatus(status, pageable);
    }

    @Transactional
    public Review moderateReview(UUID reviewId, ReviewModerationStatus status, UUID adminId) {
        Review review = reviews.findById(reviewId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND",
                        "Review " + reviewId + " was not found"));
        review.moderate(status, adminId);
        Review saved = reviews.save(review);
        AUDIT.info("review_moderated reviewId={} status={} by={}", reviewId, status, adminId);
        return saved;
    }

    private static ApiException duplicateReview() {
        return new ApiException(HttpStatus.CONFLICT, "REVIEW_DUPLICATE", "This enrollment already has a review");
    }
}
