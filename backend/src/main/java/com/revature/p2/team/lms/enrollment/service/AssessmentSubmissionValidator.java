
package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.dto.AnswerSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentInputException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentConfigurationException;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class AssessmentSubmissionValidator {

    private final AssessmentService assessmentService;

    public AssessmentSubmissionValidator(
            AssessmentService assessmentService) {

        this.assessmentService = assessmentService;
    }

    @Transactional(readOnly = true)
    public List<ValidatedAnswer> validate(
            Long assessmentId,
            AssessmentSubmissionRequest request) {

        Map<Long, Long> submittedAnswers =
                indexSubmittedAnswers(request);

        List<Question> questions =
                assessmentService.getQuestions(assessmentId);

        if (questions.isEmpty()) {

            throw new InvalidAssessmentConfigurationException(
                    "Assessment contains no active questions.");
        }

        // Require exactly one selection for every active question before resolving options.
        validateQuestionCoverage(
                questions, submittedAnswers);

        List<ValidatedAnswer> validatedAnswers =
                new ArrayList<>();

        // Resolve answers in assessment display order.
        for (Question question : questions) {

            Long selectedOptionId =
                    submittedAnswers.get(question.getId());

            QuestionOption selectedOption =
                    resolveSelectedOption(
                            question.getId(),
                            selectedOptionId);

            validatedAnswers.add(
                    new ValidatedAnswer(
                            question, selectedOption));
        }

        return List.copyOf(validatedAnswers);
    }

    private Map<Long, Long> indexSubmittedAnswers(
            AssessmentSubmissionRequest request) {

        if (request == null
                || request.answers() == null
                || request.answers().isEmpty()) {

            throw new InvalidAssessmentInputException(
                    "At least one answer is required.");
        }

        Map<Long, Long> submittedAnswers =
                new HashMap<>();

        for (AnswerSubmissionRequest answer : request.answers()) {

            validateAnswerIdentifiers(answer);

            // Reject duplicates before a later answer can overwrite an earlier selection.
            Long previousOptionId =
                    submittedAnswers.putIfAbsent(
                            answer.questionId(),
                            answer.selectedOptionId());

            if (previousOptionId != null) {

                throw new InvalidAssessmentInputException(
                        "Duplicate answer for question "
                                + answer.questionId() + ".");
            }
        }

        return submittedAnswers;
    }

    private void validateAnswerIdentifiers(
            AnswerSubmissionRequest answer) {

        if (answer == null) {

            throw new InvalidAssessmentInputException(
                    "Answer cannot be null.");
        }

        if (answer.questionId() == null
                || answer.questionId() <= 0) {

            throw new InvalidAssessmentInputException(
                    "A valid question ID is required.");
        }

        if (answer.selectedOptionId() == null
                || answer.selectedOptionId() <= 0) {

            throw new InvalidAssessmentInputException(
                    "A valid selected option ID is required.");
        }
    }

    private void validateQuestionCoverage(
            List<Question> questions,
            Map<Long, Long> submittedAnswers) {

        Set<Long> expectedQuestionIds =
                questions.stream()
                        .map(Question::getId)
                        .collect(Collectors.toSet());

        if (!expectedQuestionIds.containsAll(
                submittedAnswers.keySet())) {

            throw new InvalidAssessmentInputException(
                    "Submission contains questions that do not "
                            + "belong to this assessment.");
        }

        if (!submittedAnswers.keySet().containsAll(
                expectedQuestionIds)) {

            throw new InvalidAssessmentInputException(
                    "Every assessment question must be answered.");
        }
    }

    // Look up only active options for this question to reject inactive or unrelated selections.
    private QuestionOption resolveSelectedOption(
            Long questionId,
            Long selectedOptionId) {

        return assessmentService
                .getQuestionOptions(questionId)
                .stream()
                .filter(option ->
                        selectedOptionId.equals(option.getId()))
                .findFirst()
                .orElseThrow(() ->
                        new InvalidAssessmentInputException(
                                "Invalid selected option for question "
                                        + questionId + "."));
    }

    public record ValidatedAnswer(
            Question question,
            QuestionOption selectedOption) {
    }
}
