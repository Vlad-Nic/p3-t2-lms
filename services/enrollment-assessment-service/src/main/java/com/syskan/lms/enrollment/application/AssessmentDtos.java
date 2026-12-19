package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Separate trainer and learner views: learner questions never contain correct answers. */
public interface AssessmentDtos {

    record AssessmentRequest(@NotBlank @Size(max = 255) String title, String description, @Min(0) @Max(100) int passingPercentage) {}
    record AssessmentResponse(UUID id, UUID courseId, String title, String description,
                              AssessmentStatus status, int passingPercentage) {

        static AssessmentResponse from(Assessment a) {

            return new AssessmentResponse(a.getId(), a.getCourseId(), a.getTitle(), a.getDescription(),
                    a.getStatus(), a.getPassMark());
        }
    }

    record Option(@NotNull UUID id, @NotBlank String text) {}
    record QuestionRequest(@Positive int position, @NotBlank String prompt, @NotNull QuestionType type, @Positive int points,
                           @NotNull List<@NotNull @Valid Option> options, @NotNull List<@NotNull UUID> correctAnswers) {}
    record TrainerQuestion(UUID id, int position, String prompt, QuestionType type, int points,
                           List<Option> options, List<UUID> correctAnswers, QuestionSource source,
                           QuestionStatus status) {}
    record LearnerQuestion(UUID id, int position, String prompt, QuestionType type, int points, List<Option> options) {}
    record TrainerDetail(AssessmentResponse assessment, List<TrainerQuestion> questions) {}
    record LearnerDetail(AssessmentResponse assessment, List<LearnerQuestion> questions) {}
    record AnswerSubmission(@NotNull UUID questionId, @NotEmpty List<@NotNull UUID> selectedOptionIds) {}
    record SubmissionRequest(@NotEmpty List<@NotNull @Valid AnswerSubmission> answers) {}
    record GradedAnswer(UUID questionId, String questionText, List<UUID> selectedOptionIds,
                        List<String> selectedOptionTexts, int awardedPoints, int maxPoints) {}
    record AttemptResponse(UUID id, UUID assessmentId, UUID enrollmentId, UUID learnerId,
                           int score, int maxScore, boolean passed, Instant submittedAt,
                           List<GradedAnswer> answers) {}
}
