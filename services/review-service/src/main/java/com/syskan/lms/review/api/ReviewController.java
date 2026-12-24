package com.syskan.lms.review.api;

import com.syskan.lms.review.application.RatingSummary;
import com.syskan.lms.review.application.ReviewService;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews", description = "Course reviews, ratings and moderation")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/enrollments/{enrollmentId}/reviews")
    @PreAuthorize("hasRole('LEARNER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Review a completed course (learner who owns the enrollment)")
    public ReviewResponse createReview(@PathVariable UUID enrollmentId,
            JwtAuthenticationToken caller,
            @Valid @RequestBody CreateReviewRequest request) {
        return ReviewResponse.from(reviewService.createReview(enrollmentId, userId(caller), request.rating(),
                request.comment()));
    }

    @GetMapping("/enrollments/{enrollmentId}/review")
    @PreAuthorize("hasRole('LEARNER')")
    @Operation(summary = "The learner's own review for an enrollment, visible or hidden")
    public ReviewResponse getMyReview(@PathVariable UUID enrollmentId, JwtAuthenticationToken caller) {
        return ReviewResponse.from(reviewService.getMyReview(enrollmentId, userId(caller)));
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

    @GetMapping("/admin/reviews")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Every review for moderation, newest first, optionally only VISIBLE or HIDDEN (admin)")
    public PageResponse<ReviewResponse> getReviewsForModeration(
            @RequestParam(required = false) ReviewModerationStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(reviewService.getReviewsForModeration(status, pageable).map(ReviewResponse::from));
    }

    @PatchMapping("/admin/reviews/{reviewId}/moderation")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Hide or show a review (admin)")
    public ReviewResponse moderateReview(@PathVariable UUID reviewId,
            JwtAuthenticationToken caller,
            @Valid @RequestBody ModerateReviewRequest request) {
        return ReviewResponse.from(reviewService.moderateReview(reviewId, request.status(), userId(caller)));
    }

    static UUID userId(JwtAuthenticationToken caller) {
        return UUID.fromString(caller.getToken().getSubject());
    }
}
