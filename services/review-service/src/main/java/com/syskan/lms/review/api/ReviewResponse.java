package com.syskan.lms.review.api;

import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        UUID enrollmentId,
        UUID courseId,
        UUID learnerId,
        int rating,
        String comment,
        ReviewModerationStatus moderationStatus,
        Instant createdAt,
        Instant updatedAt) {

    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getEnrollmentId(),
                review.getCourseId(),
                review.getLearnerId(),
                review.getRating(),
                review.getComment(),
                review.getModerationStatus(),
                review.getCreatedAt(),
                review.getUpdatedAt());
    }
}
