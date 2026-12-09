package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.AnswerSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AssessmentSubmissionRequest;
import com.revature.p2.team.lms.enrollment.dto.AttemptAnswerResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptResponse;
import com.revature.p2.team.lms.enrollment.dto.AssessmentAttemptDetailResponse;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;
import com.revature.p2.team.lms.enrollment.model.AttemptAnswer;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentSubmissionDtoTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private Assessment assessment;
    private Enrollment enrollment;
    private Question question;
    private QuestionOption correctOption;
    private QuestionOption incorrectOption;
    private AssessmentAttempt attempt;

    @BeforeAll
    static void initializeValidator() {

        validatorFactory =
                Validation.buildDefaultValidatorFactory();

        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {

        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {

        assessment = new Assessment(
                100L, "Java Fundamentals");

        assessment.setPassingPercentage(70);

        enrollment = new Enrollment(10L, 100L);

        question = new Question(
                assessment,
                "Which keyword is used for inheritance?",
                1);

        question.setPoints(5);

        correctOption = new QuestionOption(
                question, "extends", true, 1);

        incorrectOption = new QuestionOption(
                question, "import", false, 2);

        attempt = new AssessmentAttempt(
                assessment, enrollment, 8, 10);

        ReflectionTestUtils.setField(
                assessment, "id", 1L);

        ReflectionTestUtils.setField(
                enrollment, "id", 2L);

        ReflectionTestUtils.setField(
                question, "id", 3L);

        ReflectionTestUtils.setField(
                correctOption, "id", 4L);

        ReflectionTestUtils.setField(
                incorrectOption, "id", 5L);

        ReflectionTestUtils.setField(
                attempt, "id", 6L);
    }

    @Test
    void answerSubmissionRequest_shouldAcceptValidRequest() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(3L, 4L);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void answerSubmissionRequest_shouldRejectNullQuestionId() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(null, 4L);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void answerSubmissionRequest_shouldRejectZeroQuestionId() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(0L, 4L);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void answerSubmissionRequest_shouldRejectNegativeQuestionId() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(-1L, 4L);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void answerSubmissionRequest_shouldRejectNullSelectedOptionId() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(3L, null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void answerSubmissionRequest_shouldRejectZeroSelectedOptionId() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(3L, 0L);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void answerSubmissionRequest_shouldRejectNegativeSelectedOptionId() {

        AnswerSubmissionRequest request =
                new AnswerSubmissionRequest(3L, -1L);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentSubmissionRequest_shouldAcceptValidAnswers() {

        AssessmentSubmissionRequest request =
                new AssessmentSubmissionRequest(
                        List.of(
                                new AnswerSubmissionRequest(3L, 4L),
                                new AnswerSubmissionRequest(7L, 8L)));

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentSubmissionRequest_shouldRejectNullAnswers() {

        AssessmentSubmissionRequest request =
                new AssessmentSubmissionRequest(null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentSubmissionRequest_shouldRejectEmptyAnswers() {

        AssessmentSubmissionRequest request =
                new AssessmentSubmissionRequest(List.of());

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentSubmissionRequest_shouldRejectInvalidNestedAnswer() {

        AssessmentSubmissionRequest request =
                new AssessmentSubmissionRequest(
                        List.of(
                                new AnswerSubmissionRequest(null, 4L)));

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentSubmissionRequest_shouldRejectNullAnswerElement() {

        AssessmentSubmissionRequest request =
                new AssessmentSubmissionRequest(
                        Arrays.asList(
                                new AnswerSubmissionRequest(3L, 4L),
                                null));

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void attemptAnswerResponse_shouldMapCorrectAnswer() {

        AttemptAnswer answer = new AttemptAnswer(
                attempt, question, correctOption);

        ReflectionTestUtils.setField(answer, "id", 7L);

        AttemptAnswerResponse response =
                AttemptAnswerResponse.from(answer);

        assertEquals(7L, response.id());
        assertEquals(3L, response.questionId());
        assertEquals(4L, response.selectedOptionId());
        assertEquals(5, response.awardedPoints());
    }

    @Test
    void attemptAnswerResponse_shouldMapIncorrectAnswer() {

        AttemptAnswer answer = new AttemptAnswer(
                attempt, question, incorrectOption);

        AttemptAnswerResponse response =
                AttemptAnswerResponse.from(answer);

        assertEquals(5L, response.selectedOptionId());
        assertEquals(0, response.awardedPoints());
    }

    @Test
    void assessmentAttemptResponse_shouldMapAttemptIdentifiers() {

        AssessmentAttemptResponse response =
                AssessmentAttemptResponse.from(attempt);

        assertEquals(6L, response.id());
        assertEquals(1L, response.assessmentId());
        assertEquals(2L, response.enrollmentId());
        assertEquals(10L, response.learnerId());
    }

    @Test
    void assessmentAttemptResponse_shouldMapScore() {

        AssessmentAttemptResponse response =
                AssessmentAttemptResponse.from(attempt);

        assertEquals(8, response.score());
        assertEquals(10, response.maxScore());
        assertEquals(80.0, response.percentage(), 0.001);
    }

    @Test
    void assessmentAttemptResponse_shouldMapPassingResult() {

        AssessmentAttemptResponse response =
                AssessmentAttemptResponse.from(attempt);

        assertTrue(response.passed());
    }

    @Test
    void assessmentAttemptResponse_shouldMapFailingResult() {

        AssessmentAttempt failedAttempt =
                new AssessmentAttempt(
                        assessment, enrollment, 6, 10);

        AssessmentAttemptResponse response =
                AssessmentAttemptResponse.from(failedAttempt);

        assertFalse(response.passed());
        assertEquals(60.0, response.percentage(), 0.001);
    }

    @Test
    void assessmentAttemptResponse_shouldMapSubmissionTimestamp() {

        AssessmentAttemptResponse response =
                AssessmentAttemptResponse.from(attempt);

        assertNotNull(response.submittedAt());

        assertEquals(
                attempt.getSubmittedAt(),
                response.submittedAt());
    }

    @Test
    void assessmentAttemptDetailResponse_shouldContainAttemptAndAnswers() {

        AttemptAnswer answer = new AttemptAnswer(
                attempt, question, correctOption);

        AssessmentAttemptResponse attemptResponse =
                AssessmentAttemptResponse.from(attempt);

        AttemptAnswerResponse answerResponse =
                AttemptAnswerResponse.from(answer);

        AssessmentAttemptDetailResponse response =
                new AssessmentAttemptDetailResponse(
                        attemptResponse,
                        List.of(answerResponse));

        assertEquals(attemptResponse, response.attempt());
        assertEquals(1, response.answers().size());
        assertEquals(answerResponse, response.answers().getFirst());
    }

    @Test
    void answerSubmissionRequest_shouldOnlyAcceptAnswerIdentifiers() {

        List<String> fieldNames = Arrays.stream(
                        AnswerSubmissionRequest.class
                                .getRecordComponents())
                .map(component -> component.getName())
                .toList();

        assertEquals(
                List.of("questionId", "selectedOptionId"),
                fieldNames);
    }
    @Test
    void attemptMetadataIncludesCourseTitleAndThreshold() {
        var response = AssessmentAttemptResponse.from(attempt);
        assertEquals(assessment.getCourseId(), response.courseId());
        assertEquals(assessment.getTitle(), response.assessmentTitle());
        assertEquals(assessment.getPassingPercentage(), response.passingPercentage());
    }

    @Test
    void answerMetadataIncludesHistoricalQuestionAndSelectedOption() {
        var answer = new AttemptAnswer(attempt, question, correctOption);
        var response = AttemptAnswerResponse.from(answer);
        assertEquals(answer.getQuestion().getQuestionText(), response.questionText());
        assertEquals(answer.getSelectedOption().getOptionText(), response.selectedOptionText());
        assertEquals(answer.getQuestion().getPoints(), response.maxPoints());
    }
}
