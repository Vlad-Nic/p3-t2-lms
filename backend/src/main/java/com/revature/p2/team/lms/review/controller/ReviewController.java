package com.revature.p2.team.lms.review.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.revature.p2.team.lms.review.dto.CreateReviewRequest;
import com.revature.p2.team.lms.review.dto.ModerateReviewRequest;
import com.revature.p2.team.lms.review.dto.ModerationQueueItemResponse;
import com.revature.p2.team.lms.review.dto.RatingSummaryResponse;
import com.revature.p2.team.lms.review.dto.ReviewResponse;
import com.revature.p2.team.lms.review.service.ReviewService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews", description = "Course reviews, ratings and moderation")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/enrollments/{enrollmentId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Review a completed course (learner who owns the enrollment)")
    public ReviewResponse createReview(@PathVariable Long enrollmentId, @Valid @RequestBody CreateReviewRequest request) {
        return reviewService.createReview(enrollmentId, request);
    }

    @GetMapping("/enrollments/{enrollmentId}/review")
    @Operation(summary = "The learner's own review for an enrollment, in any moderation status")
    public ReviewResponse getMyReview(@PathVariable Long enrollmentId) {
        return reviewService.getMyReview(enrollmentId);
    }

    @GetMapping("/courses/{courseId}/reviews")
    @Operation(summary = "Published reviews for a course, newest first")
    public List<ReviewResponse> getCourseReviews(@PathVariable Long courseId) {
        return reviewService.getCourseReviews(courseId);
    }

    @GetMapping("/courses/{courseId}/rating")
    @Operation(summary = "Average rating and review count for a course")
    public RatingSummaryResponse getCourseRating(@PathVariable Long courseId) {
        return reviewService.getCourseRating(courseId);
    }

    @GetMapping("/reviews/moderation-queue")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reviews waiting for moderation with course title and learner name, oldest first (admin)")
    public List<ModerationQueueItemResponse> getModerationQueue() {
        return reviewService.getModerationQueue();
    }

    @PatchMapping("/reviews/{reviewId}/moderation")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Publish or hide a review (admin)")
    public ReviewResponse moderateReview(@PathVariable Long reviewId, @Valid @RequestBody ModerateReviewRequest request) {
        return reviewService.moderateReview(reviewId, request.status());
    }
}
