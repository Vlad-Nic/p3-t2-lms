package com.revature.p2.team.lms.review.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.review.dto.CreateReviewRequest;
import com.revature.p2.team.lms.review.dto.ModerationQueueItemResponse;
import com.revature.p2.team.lms.review.dto.RatingSummaryResponse;
import com.revature.p2.team.lms.review.dto.ReviewResponse;
import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;
import com.revature.p2.team.lms.review.integration.CourseVisibility;
import com.revature.p2.team.lms.review.integration.EnrollmentLookup;
import com.revature.p2.team.lms.review.integration.EnrollmentSnapshot;
import com.revature.p2.team.lms.review.model.Review;
import com.revature.p2.team.lms.review.repository.ReviewRepository;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final EnrollmentLookup enrollmentLookup;
    private final CurrentUser currentUser;
    private final CourseVisibility courseVisibility;
    private final IdentityService identityService;

    public ReviewService(ReviewRepository reviewRepository, EnrollmentLookup enrollmentLookup,
            CurrentUser currentUser, CourseVisibility courseVisibility, IdentityService identityService) {
        this.reviewRepository = reviewRepository;
        this.enrollmentLookup = enrollmentLookup;
        this.currentUser = currentUser;
        this.courseVisibility = courseVisibility;
        this.identityService = identityService;
    }

    @Transactional
    public ReviewResponse createReview(Long enrollmentId, CreateReviewRequest request) {
        EnrollmentSnapshot enrollment = enrollmentLookup.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment " + enrollmentId + " was not found"));

        if (!enrollment.learnerId().equals(currentUser.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED",
                    "Only the enrolled learner can review this course");
        }
        if (!enrollment.completed()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED",
                    "The course must be completed before it can be reviewed");
        }
        if (reviewRepository.existsByEnrollmentId(enrollmentId)) {
            throw new ConflictException("REVIEW_DUPLICATE", "This enrollment already has a review");
        }

        Review review = new Review(
                enrollment.enrollmentId(),
                enrollment.courseId(),
                enrollment.learnerId(),
                request.rating(),
                request.content());

        return ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public ReviewResponse getMyReview(Long enrollmentId) {
        EnrollmentSnapshot enrollment = enrollmentLookup.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment " + enrollmentId + " was not found"));

        if (!enrollment.learnerId().equals(currentUser.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED",
                    "Only the enrolled learner can see this review");
        }

        return reviewRepository.findByEnrollmentIdAndActiveTrue(enrollmentId)
                .map(ReviewResponse::from)
                .orElseThrow(() -> new NotFoundException("Enrollment " + enrollmentId + " has no review"));
    }

    @Transactional
    public ReviewResponse moderateReview(Long reviewId, ReviewModerationStatus status) {
        requireAdmin();
        if (status == ReviewModerationStatus.WAITING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MODERATION_STATUS",
                    "A review can only be moderated to PUBLISHED or HIDDEN");
        }

        Review review = reviewRepository.findById(reviewId)
                .filter(Review::isActive)
                .orElseThrow(() -> new NotFoundException("Review " + reviewId + " was not found"));

        review.moderate(status, currentUser.id().toString());
        return ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getCourseReviews(Long courseId) {
        courseVisibility.requireVisible(courseId);
        return reviewRepository
                .findAllByCourseIdAndModerationStatusAndActiveTrueOrderByCreatedAtDesc(courseId, ReviewModerationStatus.PUBLISHED)
                .stream()
                .map(ReviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ModerationQueueItemResponse> getModerationQueue() {
        requireAdmin();
        Map<Long, String> courseTitles = new HashMap<>();
        Map<Long, String> learnerNames = new HashMap<>();
        return reviewRepository
                .findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING)
                .stream()
                .map(review -> ModerationQueueItemResponse.of(
                        review,
                        courseTitles.computeIfAbsent(review.getCourseId(), this::courseTitle),
                        learnerNames.computeIfAbsent(review.getLearnerId(), this::learnerName)))
                .toList();
    }

    @Transactional(readOnly = true)
    public RatingSummaryResponse getCourseRating(Long courseId) {
        courseVisibility.requireVisible(courseId);
        Double average = reviewRepository.averageRating(courseId, ReviewModerationStatus.PUBLISHED);
        long count = reviewRepository.countByCourseIdAndModerationStatusAndActiveTrue(courseId, ReviewModerationStatus.PUBLISHED);
        return new RatingSummaryResponse(courseId, average == null ? 0.0 : average, count);
    }

    private String courseTitle(Long courseId) {
        return courseVisibility.findTitle(courseId).orElse("");
    }

    private String learnerName(Long learnerId) {
        return identityService.findUserById(learnerId)
                .map(user -> (nullToEmpty(user.firstName()) + " " + nullToEmpty(user.lastName())).trim())
                .orElse("");
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private void requireAdmin() {
        if (!currentUser.hasRole(RoleName.ADMIN)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_ONLY", "Only an admin can moderate reviews");
        }
    }
}
