package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Separate trainer and learner views: learner questions never contain correct answers. */
public interface AssessmentDtos {
    record AssessmentRequest(String title, String description, int passingPercentage) {}
    record AssessmentResponse(UUID id, UUID courseId, String title, String description,
                              AssessmentStatus status, int passingPercentage) {
        static AssessmentResponse from(Assessment a) {
            return new AssessmentResponse(a.getId(), a.getCourseId(), a.getTitle(), a.getDescription(),
                    a.getStatus(), a.getPassMark());
        }
    }

    record Option(UUID id, String text) {}
    record QuestionRequest(int position, String prompt, QuestionType type, int points,
                           List<Option> options, List<UUID> correctAnswers) {}
    record TrainerQuestion(UUID id, int position, String prompt, QuestionType type, int points,
                           List<Option> options, List<UUID> correctAnswers, QuestionSource source,
                           QuestionStatus status) {}
    record LearnerQuestion(UUID id, int position, String prompt, QuestionType type, int points,
                           List<Option> options) {}
    record TrainerDetail(AssessmentResponse assessment, List<TrainerQuestion> questions) {}
    record LearnerDetail(AssessmentResponse assessment, List<LearnerQuestion> questions) {}
    record AnswerSubmission(UUID questionId, List<UUID> selectedOptionIds) {}
    record SubmissionRequest(List<AnswerSubmission> answers) {}
    record GradedAnswer(UUID questionId, String questionText, List<UUID> selectedOptionIds,
                        List<String> selectedOptionTexts, int awardedPoints, int maxPoints) {}
    record AttemptResponse(UUID id, UUID assessmentId, UUID enrollmentId, UUID learnerId,
                           int score, int maxScore, boolean passed, Instant submittedAt,
                           List<GradedAnswer> answers) {}
}
