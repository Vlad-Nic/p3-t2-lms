package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static com.syskan.lms.enrollment.application.AssessmentProblem.Code.*;
import static org.assertj.core.api.Assertions.*;

class QuestionRulesTest {
    private final AssessmentJson json = new AssessmentJson();
    private final QuestionRules rules = new QuestionRules(json);
    private final UUID yes = UUID.randomUUID(), no = UUID.randomUUID(), other = UUID.randomUUID();
    private final List<Option> options = List.of(new Option(yes, "Yes"), new Option(no, "No"));

    @Test
    void validateDraftRejectsInvalidShape() {
        invalid(null);
        invalid(new QuestionRequest(0, "Q", QuestionType.SINGLE_CHOICE, 1, options, List.of(yes)));
        invalid(new QuestionRequest(1, "Q", QuestionType.SINGLE_CHOICE, 0, options, List.of(yes)));
        invalid(new QuestionRequest(1, null, QuestionType.SINGLE_CHOICE, 1, options, List.of(yes)));
        invalid(new QuestionRequest(1, " ", QuestionType.SINGLE_CHOICE, 1, options, List.of(yes)));
        invalid(new QuestionRequest(1, "Q", null, 1, options, List.of(yes)));
        invalid(new QuestionRequest(1, "Q", QuestionType.SINGLE_CHOICE, 1, null, List.of(yes)));
        invalid(new QuestionRequest(1, "Q", QuestionType.SINGLE_CHOICE, 1, options, null));
        invalid(request(Collections.singletonList(null), List.of()));
        invalid(request(List.of(new Option(null, "Yes")), List.of()));
        invalid(request(List.of(new Option(yes, null)), List.of()));
        invalid(request(List.of(new Option(yes, " ")), List.of()));
        invalid(request(List.of(new Option(yes, "A"), new Option(yes, "B")), List.of()));
        invalid(request(options, List.of(other)));
        invalid(request(options, List.of(yes, yes)));
        assertThatCode(() -> rules.validateDraft(request(options, List.of(yes)))).doesNotThrowAnyException();
    }

    @Test
    void publicationRejectsMissingOrInvalidCorrectAnswers() {
        badPublication(question(QuestionType.SINGLE_CHOICE, options, List.of(), 1, QuestionSource.MANUAL));
        badPublication(question(QuestionType.SINGLE_CHOICE, options, List.of(yes, no), 1, QuestionSource.MANUAL));
        badPublication(question(QuestionType.TRUE_FALSE,
                List.of(new Option(yes, "True"), new Option(no, "False"), new Option(other, "Maybe")),
                List.of(yes), 1, QuestionSource.MANUAL));
        badPublication(question(QuestionType.TRUE_FALSE, options, List.of(yes), 1, QuestionSource.MANUAL));
    }

    @Test
    void publicationRejectsIntegerOverflow() {
        Question huge = question(QuestionType.SINGLE_CHOICE, options, List.of(yes), Integer.MAX_VALUE, QuestionSource.MANUAL);
        Question normal = question(QuestionType.SINGLE_CHOICE, options, List.of(yes), 1, QuestionSource.MANUAL);
        assertThatThrownBy(() -> rules.validatePublication(List.of(huge, normal)))
                .isInstanceOfSatisfying(AssessmentProblem.class, e -> assertThat(e.getCode()).isEqualTo(INVALID_CONFIGURATION));
    }

    private void invalid(QuestionRequest request) {
        assertThatThrownBy(() -> rules.validateDraft(request)).isInstanceOfSatisfying(AssessmentProblem.class,
                e -> assertThat(e.getCode()).isEqualTo(INVALID_INPUT));
    }
    private void badPublication(Question question) {
        assertThatThrownBy(() -> rules.validatePublication(List.of(question))).isInstanceOfSatisfying(AssessmentProblem.class,
                e -> assertThat(e.getCode()).isEqualTo(INVALID_CONFIGURATION));
    }
    private QuestionRequest request(List<Option> options, List<UUID> correct) {
        return new QuestionRequest(1, "Question", QuestionType.SINGLE_CHOICE, 1, options, correct);
    }
    private Question question(QuestionType type, List<Option> options, List<UUID> correct, int points, QuestionSource source) {
        return new Question(UUID.randomUUID(), 1, "Prompt", type, json.write(options), json.write(correct),
                source, points, UUID.randomUUID());
    }
}
