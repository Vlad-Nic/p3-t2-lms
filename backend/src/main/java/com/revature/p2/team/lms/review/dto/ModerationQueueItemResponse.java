package com.revature.p2.team.lms.review.dto;

import java.time.Instant;

import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;
import com.revature.p2.team.lms.review.model.Review;

public record ModerationQueueItemResponse(
        Long id,
        Long enrollmentId,
        Long courseId,
        String courseTitle,
        Long learnerId,
        String learnerName,
        Integer rating,
        String content,
        ReviewModerationStatus moderationStatus,
        Instant createdAt) {

    public static ModerationQueueItemResponse of(Review review, String courseTitle, String learnerName) {
        return new ModerationQueueItemResponse(
                review.getId(),
                review.getEnrollmentId(),
                review.getCourseId(),
                courseTitle,
                review.getLearnerId(),
                learnerName,
                review.getRating(),
                review.getContent(),
                review.getModerationStatus(),
                review.getCreatedAt());
    }
}
