package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.model.*;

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

class AssessmentDtoTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private Assessment assessment;
    private Question question;
    private QuestionOption option;

    @BeforeAll
    static void setUpValidator() {

        validatorFactory = Validation.buildDefaultValidatorFactory();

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

        assessment.setDescription("Complete all questions.");

        question = new Question(
                assessment,
                "Which keyword is used for inheritance?",
                1);

        question.setPoints(5);

        option = new QuestionOption(
                question, "extends", true, 1);

        ReflectionTestUtils.setField(
                assessment, "id", 1L);

        ReflectionTestUtils.setField(
                question, "id", 2L);

        ReflectionTestUtils.setField(
                option, "id", 3L);
    }

    @Test
    void assessmentResponse_shouldMapAssessmentFields() {

        AssessmentResponse response = AssessmentResponse.from(assessment);

        assertEquals(1L, response.id());
        assertEquals(100L, response.courseId());
        assertEquals("Java Fundamentals", response.title());

        assertEquals(
                "Complete all questions.",
                response.description());

        assertEquals(
                AssessmentStatus.DRAFT,
                response.status());

        assertEquals(70, response.passingPercentage());
    }

    @Test
    void questionResponse_shouldMapQuestionFields() {

        QuestionResponse response = QuestionResponse.from(question);

        assertEquals(2L, response.id());
        assertEquals(1L, response.assessmentId());

        assertEquals(
                question.getQuestionText(),
                response.questionText());

        assertEquals(5, response.points());
        assertEquals(1, response.displayOrder());
    }

    @Test
    void questionOptionResponse_shouldIncludeCorrectAnswer() {

        QuestionOptionResponse response = QuestionOptionResponse.from(option);

        assertEquals(3L, response.id());
        assertEquals(2L, response.questionId());
        assertEquals("extends", response.optionText());
        assertTrue(response.correct());
        assertEquals(1, response.displayOrder());
    }

    @Test
    void learnerQuestionOptionResponse_shouldMapAllowedFields() {

        LearnerQuestionOptionResponse response = LearnerQuestionOptionResponse.from(option);

        assertEquals(3L, response.id());
        assertEquals("extends", response.optionText());
        assertEquals(1, response.displayOrder());
    }

    @Test
    void learnerQuestionResponse_shouldMapQuestionAndOptions() {

        LearnerQuestionResponse response = LearnerQuestionResponse.from(
                question, List.of(option));

        assertEquals(2L, response.id());

        assertEquals(
                question.getQuestionText(),
                response.questionText());

        assertEquals(5, response.points());
        assertEquals(1, response.displayOrder());
        assertEquals(1, response.options().size());

        assertEquals(
                "extends",
                response.options().getFirst().optionText());
    }

    @Test
    void learnerQuestionResponse_shouldSupportEmptyOptions() {

        LearnerQuestionResponse response = LearnerQuestionResponse.from(
                question, List.of());

        assertTrue(response.options().isEmpty());
    }

    @Test
    void learnerQuestionOptionResponse_shouldOnlyContainAllowedFields() {

        List<String> fieldNames = Arrays.stream(
                LearnerQuestionOptionResponse.class
                        .getRecordComponents())
                .map(component -> component.getName())
                .toList();

        assertEquals(
                List.of("id", "optionText", "displayOrder"),
                fieldNames);
    }

    @Test
    void assessmentRequest_shouldAcceptValidRequest() {

        AssessmentRequest request = new AssessmentRequest(
                "Java Fundamentals", "Description", 70);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentRequest_shouldRejectBlankTitle() {

        AssessmentRequest request = new AssessmentRequest(" ", null, 70);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentRequest_shouldRejectExcessiveTitleLength() {

        AssessmentRequest request = new AssessmentRequest("A".repeat(256), null, 70);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentRequest_shouldRejectNegativePassingPercentage() {

        AssessmentRequest request = new AssessmentRequest("Java", null, -1);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentRequest_shouldRejectPassingPercentageAbove100() {

        AssessmentRequest request = new AssessmentRequest("Java", null, 101);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void assessmentRequest_shouldRejectMissingPassingPercentage() {

        AssessmentRequest request = new AssessmentRequest("Java", null, null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionRequest_shouldAcceptValidRequest() {

        QuestionRequest request = new QuestionRequest("Sample question", 5, 1);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void questionRequest_shouldRejectBlankQuestionText() {

        QuestionRequest request = new QuestionRequest("", 5, 1);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionRequest_shouldRejectZeroPoints() {

        QuestionRequest request = new QuestionRequest("Sample question", 0, 1);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionRequest_shouldRejectInvalidDisplayOrder() {

        QuestionRequest request = new QuestionRequest("Sample question", 5, 0);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionRequest_shouldRejectMissingPoints() {

        QuestionRequest request = new QuestionRequest("Sample question", null, 1);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionOptionRequest_shouldAcceptCorrectOption() {

        QuestionOptionRequest request = new QuestionOptionRequest("extends", true, 1);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void questionOptionRequest_shouldAcceptIncorrectOption() {

        QuestionOptionRequest request = new QuestionOptionRequest("implements", false, 2);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void questionOptionRequest_shouldRejectBlankOptionText() {

        QuestionOptionRequest request = new QuestionOptionRequest("", true, 1);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionOptionRequest_shouldRejectMissingCorrectFlag() {

        QuestionOptionRequest request = new QuestionOptionRequest("extends", null, 1);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void questionOptionRequest_shouldRejectInvalidDisplayOrder() {

        QuestionOptionRequest request = new QuestionOptionRequest("extends", true, 0);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void trainerAssessmentDetailResponse_shouldContainCorrectAnswers() {

        var questionDetail = new TrainerAssessmentDetailResponse.TrainerQuestionDetail(
                QuestionResponse.from(question),
                List.of(QuestionOptionResponse.from(option)));

        var response = new TrainerAssessmentDetailResponse(
                AssessmentResponse.from(assessment),
                List.of(questionDetail));

        assertEquals(1L, response.assessment().id());
        assertEquals(1, response.questions().size());

        assertTrue(
                response.questions()
                        .getFirst()
                        .options()
                        .getFirst()
                        .correct());
    }

    @Test
    void learnerAssessmentDetailResponse_shouldContainLearnerQuestions() {

        var response = new LearnerAssessmentDetailResponse(
                AssessmentResponse.from(assessment),
                List.of(
                        LearnerQuestionResponse.from(
                                question, List.of(option))));

        assertEquals(1L, response.assessment().id());
        assertEquals(1, response.questions().size());

        assertEquals(
                "extends",
                response.questions()
                        .getFirst()
                        .options()
                        .getFirst()
                        .optionText());
    }
}