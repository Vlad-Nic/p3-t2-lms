package com.revature.p2.team.lms.review.dto;

import java.time.Instant;

import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;
import com.revature.p2.team.lms.review.model.Review;

public record ReviewResponse(
        Long id,
        Long enrollmentId,
        Long courseId,
        Long learnerId,
        Integer rating,
        String content,
        ReviewModerationStatus moderationStatus,
        Instant createdAt) {

    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getEnrollmentId(),
                review.getCourseId(),
                review.getLearnerId(),
                review.getRating(),
                review.getContent(),
                review.getModerationStatus(),
                review.getCreatedAt());
    }
}
