package com.syskan.lms.review.api;

import com.syskan.lms.review.application.RatingSummary;
import com.syskan.lms.review.application.ReviewService;
import com.syskan.lms.review.common.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews", description = "Course reviews, ratings and moderation")
public class ReviewController {

    static final String USER_ID = "X-User-Id";
    static final String USER_ROLES = "X-User-Roles";

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/enrollments/{enrollmentId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Review a completed course (learner who owns the enrollment)")
    public ReviewResponse createReview(@PathVariable UUID enrollmentId,
            @RequestHeader(USER_ID) UUID userId,
            @Valid @RequestBody CreateReviewRequest request) {
        return ReviewResponse.from(reviewService.createReview(enrollmentId, userId, request.rating(), request.comment()));
    }

    @GetMapping("/enrollments/{enrollmentId}/review")
    @Operation(summary = "The learner's own review for an enrollment, visible or hidden")
    public ReviewResponse getMyReview(@PathVariable UUID enrollmentId, @RequestHeader(USER_ID) UUID userId) {
        return ReviewResponse.from(reviewService.getMyReview(enrollmentId, userId));
    }

    @GetMapping("/courses/{courseId}/reviews")
    @Operation(summary = "Visible reviews for a course, newest first, paged")
    public PageResponse<ReviewResponse> getCourseReviews(@PathVariable UUID courseId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(reviewService.getCourseReviews(courseId, pageable).map(ReviewResponse::from));
    }

    @GetMapping("/courses/{courseId}/rating")
    @Operation(summary = "Average rating and count of visible reviews for a course")
    public RatingSummary getCourseRating(@PathVariable UUID courseId) {
        return reviewService.getCourseRating(courseId);
    }

    @PatchMapping("/admin/reviews/{reviewId}/moderation")
    @Operation(summary = "Hide or show a review (admin)")
    public ReviewResponse moderateReview(@PathVariable UUID reviewId,
            @RequestHeader(USER_ID) UUID userId,
            @RequestHeader(value = USER_ROLES, defaultValue = "") String roles,
            @Valid @RequestBody ModerateReviewRequest request) {
        requireAdmin(roles);
        return ReviewResponse.from(reviewService.moderateReview(reviewId, request.status(), userId));
    }

    private static void requireAdmin(String roles) {
        boolean admin = Arrays.stream(roles.split(","))
                .map(String::trim)
                .anyMatch("ADMIN"::equalsIgnoreCase);
        if (!admin) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_ONLY", "Only an admin can moderate reviews");
        }
    }
}
