package com.revature.p2.team.lms.enrollment.dto;

import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;

import java.time.LocalDateTime;

public record AssessmentAttemptResponse(

        Long id,
        Long assessmentId,
        Long enrollmentId,
        Long learnerId,
        int score,
        int maxScore,
        double percentage,
        boolean passed,
        LocalDateTime submittedAt,
        Long courseId,
        String assessmentTitle,
        Integer passingPercentage,
        String learnerName

) {

    // Preserve the earlier Java constructor for existing callers; mapped responses supply metadata.
    public AssessmentAttemptResponse(Long id, Long assessmentId, Long enrollmentId, Long learnerId,
            int score, int maxScore, double percentage, boolean passed, LocalDateTime submittedAt) {
        this(id, assessmentId, enrollmentId, learnerId, score, maxScore, percentage, passed, submittedAt,
                null, null, null, null);
    }

    // Preserve the previous metadata constructor as well.
    public AssessmentAttemptResponse(Long id, Long assessmentId, Long enrollmentId, Long learnerId,
            int score, int maxScore, double percentage, boolean passed, LocalDateTime submittedAt,
            Long courseId, String assessmentTitle, Integer passingPercentage) {
        this(id, assessmentId, enrollmentId, learnerId, score, maxScore, percentage, passed, submittedAt,
                courseId, assessmentTitle, passingPercentage, null);
    }

    public static AssessmentAttemptResponse from(AssessmentAttempt attempt) {
        return from(attempt, null);
    }

    public static AssessmentAttemptResponse from(AssessmentAttempt attempt, String learnerName) {

        return new AssessmentAttemptResponse(
                attempt.getId(),
                attempt.getAssessment().getId(),
                attempt.getEnrollment().getId(),
                attempt.getEnrollment().getLearnerId(),
                attempt.getScore(),
                attempt.getMaxScore(),
                attempt.getPercentage(),
                attempt.isPassed(),
                attempt.getSubmittedAt(),
                attempt.getAssessment().getCourseId(),
                attempt.getAssessment().getTitle(),
                attempt.getAssessment().getPassingPercentage(),
                learnerName);
    }
}
