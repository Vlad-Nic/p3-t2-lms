
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.AnswerSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentInputException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentConfigurationException;
import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;
import com.revature.p2.team.lms.enrollment.service.AssessmentService;
import com.revature.p2.team.lms.enrollment.service.AssessmentSubmissionValidator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentSubmissionValidatorTest {

    @Mock
    private AssessmentService assessmentService;

    @InjectMocks
    private AssessmentSubmissionValidator validator;

    private final Long assessmentId = 1L;

    private Question firstQuestion;
    private Question secondQuestion;

    private QuestionOption firstCorrectOption;
    private QuestionOption firstIncorrectOption;

    private QuestionOption secondCorrectOption;
    private QuestionOption secondIncorrectOption;

    @BeforeEach
    void setUp() {

        Assessment assessment =
                new Assessment(100L, "Java Fundamentals");

        ReflectionTestUtils.setField(
                assessment, "id", assessmentId);

        firstQuestion = new Question(
                assessment,
                "Which keyword is used for inheritance?",
                1);

        firstQuestion.setPoints(5);

        secondQuestion = new Question(
                assessment,
                "Which keyword prevents method overriding?",
                2);

        secondQuestion.setPoints(3);

        ReflectionTestUtils.setField(
                firstQuestion, "id", 10L);

        ReflectionTestUtils.setField(
                secondQuestion, "id", 20L);

        firstCorrectOption = new QuestionOption(
                firstQuestion, "extends", true, 1);

        firstIncorrectOption = new QuestionOption(
                firstQuestion, "import", false, 2);

        secondCorrectOption = new QuestionOption(
                secondQuestion, "final", true, 1);

        secondIncorrectOption = new QuestionOption(
                secondQuestion, "static", false, 2);

        ReflectionTestUtils.setField(
                firstCorrectOption, "id", 101L);

        ReflectionTestUtils.setField(
                firstIncorrectOption, "id", 102L);

        ReflectionTestUtils.setField(
                secondCorrectOption, "id", 202L);

        ReflectionTestUtils.setField(
                secondIncorrectOption, "id", 201L);
    }

    @Test
    void validate_shouldAcceptValidSubmission() {

        mockQuestions();
        mockOptions();

        var result = validator.validate(
                assessmentId,
                submission(
                        answer(10L, 101L),
                        answer(20L, 202L)));

        assertEquals(2, result.size());

        assertSame(
                firstQuestion,
                result.getFirst().question());

        assertSame(
                firstCorrectOption,
                result.getFirst().selectedOption());

        assertSame(
                secondQuestion,
                result.getLast().question());

        assertSame(
                secondCorrectOption,
                result.getLast().selectedOption());
    }

    @Test
    void validate_shouldAcceptIncorrectAnswers() {

        mockQuestions();
        mockOptions();

        var result = validator.validate(
                assessmentId,
                submission(
                        answer(10L, 102L),
                        answer(20L, 201L)));

        assertEquals(2, result.size());

        assertSame(
                firstIncorrectOption,
                result.getFirst().selectedOption());

        assertSame(
                secondIncorrectOption,
                result.getLast().selectedOption());
    }

    @Test
    void validate_shouldPreserveAssessmentQuestionOrder() {

        mockQuestions();
        mockOptions();

        var result = validator.validate(
                assessmentId,
                submission(
                        answer(20L, 202L),
                        answer(10L, 101L)));

        assertEquals(
                10L, result.getFirst().question().getId());

        assertEquals(
                20L, result.getLast().question().getId());
    }

    @Test
    void validate_shouldRejectNullRequest() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(assessmentId, null));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectNullAnswers() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        new AssessmentSubmissionRequest(null)));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectEmptyAnswers() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission()));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectNullAnswerElement() {

        AssessmentSubmissionRequest request =
                new AssessmentSubmissionRequest(
                        Arrays.asList(
                                answer(10L, 101L),
                                null));

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId, request));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectNullQuestionId() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(answer(null, 101L))));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectNonPositiveQuestionId() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(answer(0L, 101L))));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectNullOptionId() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(answer(10L, null))));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectNonPositiveOptionId() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(answer(10L, -1L))));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectDuplicateQuestionAnswers() {

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(
                                answer(10L, 101L),
                                answer(10L, 102L))));

        verifyNoInteractions(assessmentService);
    }

    @Test
    void validate_shouldRejectMissingAnswers() {

        mockQuestions();

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(answer(10L, 101L))));

        verify(assessmentService, never())
                .getQuestionOptions(anyLong());
    }

    @Test
    void validate_shouldRejectForeignQuestion() {

        mockQuestions();

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(
                                answer(10L, 101L),
                                answer(99L, 901L))));

        verify(assessmentService, never())
                .getQuestionOptions(anyLong());
    }

    @Test
    void validate_shouldRejectExtraAnswers() {

        mockQuestions();

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(
                                answer(10L, 101L),
                                answer(20L, 202L),
                                answer(99L, 901L))));

        verify(assessmentService, never())
                .getQuestionOptions(anyLong());
    }

    @Test
    void validate_shouldRejectOptionFromDifferentQuestion() {

        mockQuestions();

        when(assessmentService.getQuestionOptions(10L))
                .thenReturn(List.of(
                        firstCorrectOption,
                        firstIncorrectOption));

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(
                                answer(10L, 202L),
                                answer(20L, 101L))));
    }

    @Test
    void validate_shouldRejectNonexistentOption() {

        mockQuestions();

        when(assessmentService.getQuestionOptions(10L))
                .thenReturn(List.of(
                        firstCorrectOption,
                        firstIncorrectOption));

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(
                                answer(10L, 999L),
                                answer(20L, 202L))));
    }

    @Test
    void validate_shouldRejectInactiveOption() {

        firstIncorrectOption.setActive(false);

        mockQuestions();

        when(assessmentService.getQuestionOptions(10L))
                .thenReturn(List.of(firstCorrectOption));

        assertThrows(
                InvalidAssessmentInputException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(
                                answer(10L, 102L),
                                answer(20L, 202L))));
    }

    @Test
    void validate_shouldRejectAssessmentWithoutQuestions() {

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of());

        assertThrows(
                InvalidAssessmentConfigurationException.class,
                () -> validator.validate(
                        assessmentId,
                        submission(answer(10L, 101L))));
    }

    private void mockQuestions() {

        when(assessmentService.getQuestions(assessmentId))
                .thenReturn(List.of(
                        firstQuestion,
                        secondQuestion));
    }

    private void mockOptions() {

        when(assessmentService.getQuestionOptions(10L))
                .thenReturn(List.of(
                        firstCorrectOption,
                        firstIncorrectOption));

        when(assessmentService.getQuestionOptions(20L))
                .thenReturn(List.of(
                        secondCorrectOption,
                        secondIncorrectOption));
    }

    private AnswerSubmissionRequest answer(
            Long questionId,
            Long selectedOptionId) {

        return new AnswerSubmissionRequest(
                questionId, selectedOptionId);
    }

    private AssessmentSubmissionRequest submission(
            AnswerSubmissionRequest... answers) {

        return new AssessmentSubmissionRequest(
                List.of(answers));
    }
}
