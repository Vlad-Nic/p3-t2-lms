package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.syskan.lms.enrollment.application.AssessmentProblem.Code.*;

@Component
public class QuestionRules {
    private final AssessmentJson json;
    public QuestionRules(AssessmentJson json) { this.json = json; }

    public void validateDraft(QuestionRequest request) {
        require(request != null, INVALID_INPUT, "Question is required");
        require(request.position() > 0, INVALID_INPUT, "Position must be positive");
        require(request.points() > 0, INVALID_INPUT, "Points must be positive");
        require(request.prompt() != null, INVALID_INPUT, "Prompt is required");
        require(!request.prompt().isBlank(), INVALID_INPUT, "Prompt is required");
        require(request.type() != null, INVALID_INPUT, "Question type is required");
        require(request.options() != null, INVALID_INPUT, "Options are required");
        require(request.correctAnswers() != null, INVALID_INPUT, "Correct answers are required");
        Set<UUID> ids = new HashSet<>();
        for (Option option : request.options()) {
            require(option != null, INVALID_INPUT, "Option is required");
            require(option.id() != null, INVALID_INPUT, "Option ID is required");
            require(option.text() != null, INVALID_INPUT, "Option text is required");
            require(!option.text().isBlank(), INVALID_INPUT, "Option text is required");
            require(ids.add(option.id()), INVALID_INPUT, "Duplicate option ID");
        }
        Set<UUID> correct = new HashSet<>();
        for (UUID id : request.correctAnswers()) {
            require(ids.contains(id), INVALID_INPUT, "Correct answer must belong to the question");
            require(correct.add(id), INVALID_INPUT, "Duplicate correct answer");
        }
    }

    public void validatePublication(List<Question> questions) {
        require(!questions.isEmpty(), INVALID_CONFIGURATION, "Assessment needs at least one question");
        long total = 0;
        for (Question question : questions) {
            require(question.getStatus() == QuestionStatus.APPROVED, INVALID_CONFIGURATION, "Approve AI drafts first");
            validateReady(question);
            total += question.getPoints();
        }
        require(total <= Integer.MAX_VALUE, INVALID_CONFIGURATION, "Total points exceed supported maximum");
    }

    /** Validate a complete question without requiring prior approval. */
    public void validateReady(Question question) {
        List<Option> options = json.options(question.getOptions());
        List<UUID> correct = json.correctAnswers(question.getCorrectAnswers());
        validateDraft(new QuestionRequest(question.getPosition(), question.getPrompt(), question.getType(),
                question.getPoints(), options, correct));
        require(options.size() >= 2, INVALID_CONFIGURATION, "Question needs at least two options");
        require(!correct.isEmpty(), INVALID_CONFIGURATION, "Question needs a correct answer");
        if (question.getType() != QuestionType.MULTI_CHOICE) {
            require(correct.size() == 1, INVALID_CONFIGURATION, "Question needs exactly one correct answer");
        }
        if (question.getType() == QuestionType.TRUE_FALSE) {
            require(options.size() == 2, INVALID_CONFIGURATION, "True/false requires two options");
            Set<String> labels = new HashSet<>();
            options.forEach(option -> labels.add(option.text().trim().toLowerCase(Locale.ROOT)));
            require(labels.equals(Set.of("true", "false")), INVALID_CONFIGURATION, "True/false options must be True and False");
        }
    }

    static void require(boolean condition, AssessmentProblem.Code code, String message) {
        if (!condition) throw new AssessmentProblem(code, message);
    }
}
