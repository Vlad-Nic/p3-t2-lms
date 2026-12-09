package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.model.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AttemptAnswerTest {

    @Test
    void persistenceCallbacks_shouldInitializeAndUpdateAuditTimestamps() {
        AttemptAnswer entity = BeanUtils.instantiateClass(AttemptAnswer.class);
        assertNull(entity.getCreatedAt());
        assertNull(entity.getModifiedAt());

        LocalDateTime beforePersist = LocalDateTime.now();
        ReflectionTestUtils.invokeMethod(entity, "onCreate");

        LocalDateTime createdAt = entity.getCreatedAt();
        assertNotNull(createdAt);
        assertFalse(createdAt.isBefore(beforePersist));
        assertFalse(createdAt.isAfter(LocalDateTime.now()));
        assertEquals(createdAt, entity.getModifiedAt());

        ReflectionTestUtils.setField(entity, "modifiedAt", createdAt.minusDays(1));
        LocalDateTime beforeUpdate = LocalDateTime.now();
        ReflectionTestUtils.invokeMethod(entity, "onUpdate");

        assertEquals(createdAt, entity.getCreatedAt());
        assertFalse(entity.getModifiedAt().isBefore(beforeUpdate));
        assertFalse(entity.getModifiedAt().isAfter(LocalDateTime.now()));
    }

    @Test
    void newEntity_shouldHaveNoIdAndAllowAuditUsersToBeUpdated() {
        QuestionOption option = new QuestionOption(question, "extends", true, 1);
        AttemptAnswer entity = new AttemptAnswer(attempt, question, option);

        assertNull(entity.getId());
        assertEquals("system", entity.getCreatedBy());
        assertEquals("system", entity.getModifiedBy());

        entity.setCreatedBy("creator");
        entity.setModifiedBy("modifier");

        assertEquals("creator", entity.getCreatedBy());
        assertEquals("modifier", entity.getModifiedBy());
    }

    private final Assessment assessment =
            new Assessment(100L, "Java Fundamentals");

    private final Enrollment enrollment =
            new Enrollment(10L, 100L);

    private final AssessmentAttempt attempt =
            new AssessmentAttempt(
                    assessment, enrollment, 5, 5);

    private final Question question =
            new Question(
                    assessment,
                    "Which keyword is used for inheritance?",
                    1);

    @Test
    void constructor_shouldSetAnswerRelationships() {

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        AttemptAnswer answer =
                new AttemptAnswer(
                        attempt, question, option);

        assertSame(attempt, answer.getAttempt());
        assertSame(question, answer.getQuestion());
        assertSame(option, answer.getSelectedOption());
    }

    @Test
    void constructor_shouldMatchSeparateInstancesWithTheSamePersistedIds() {
        Assessment reloadedAssessment = new Assessment(100L, "Java Fundamentals");
        ReflectionTestUtils.setField(assessment, "id", 1000L);
        ReflectionTestUtils.setField(reloadedAssessment, "id", 1000L);

        Question reloadedQuestion = new Question(reloadedAssessment, question.getQuestionText(), 1);
        ReflectionTestUtils.setField(question, "id", 2000L);
        ReflectionTestUtils.setField(reloadedQuestion, "id", 2000L);
        QuestionOption option = new QuestionOption(question, "extends", true, 1);

        AttemptAnswer answer = new AttemptAnswer(attempt, reloadedQuestion, option);

        assertSame(reloadedQuestion, answer.getQuestion());
        assertSame(option, answer.getSelectedOption());
        assertEquals(reloadedQuestion.getPoints(), answer.getAwardedPoints());
    }

    @Test
    void constructor_shouldRejectOptionFromQuestionWithADifferentPersistedId() {
        ReflectionTestUtils.setField(question, "id", 2000L);
        Question otherQuestion = new Question(assessment, question.getQuestionText(), 1);
        ReflectionTestUtils.setField(otherQuestion, "id", 2001L);
        QuestionOption option = new QuestionOption(otherQuestion, "extends", true, 1);

        assertThrows(IllegalArgumentException.class, () -> new AttemptAnswer(attempt, question, option));
    }

    @Test
    void constructor_shouldAwardPointsForCorrectAnswer() {

        question.setPoints(5);

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        AttemptAnswer answer =
                new AttemptAnswer(
                        attempt, question, option);

        assertEquals(5, answer.getAwardedPoints());
    }

    @Test
    void constructor_shouldAwardZeroForIncorrectAnswer() {

        question.setPoints(5);

        QuestionOption option =
                new QuestionOption(
                        question, "implements", false, 2);

        AttemptAnswer answer =
                new AttemptAnswer(
                        attempt, question, option);

        assertEquals(0, answer.getAwardedPoints());
    }

    @Test
    void constructor_shouldRejectOptionFromAnotherQuestion() {

        Question otherQuestion =
                new Question(
                        assessment, "Another question", 2);

        QuestionOption option =
                new QuestionOption(
                        otherQuestion, "Sample answer", true, 1);

        assertThrows(
                IllegalArgumentException.class,
                () -> new AttemptAnswer(
                        attempt, question, option));
    }

    @Test
    void constructor_shouldRejectQuestionFromAnotherAssessment() {

        Assessment otherAssessment =
                new Assessment(100L, "Another assessment");

        Question otherQuestion =
                new Question(
                        otherAssessment, "Another question", 1);

        QuestionOption option =
                new QuestionOption(
                        otherQuestion, "Sample answer", true, 1);

        assertThrows(
                IllegalArgumentException.class,
                () -> new AttemptAnswer(
                        attempt, otherQuestion, option));
    }

    @Test
    void newAnswer_shouldBeActive() {

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        AttemptAnswer answer =
                new AttemptAnswer(
                        attempt, question, option);

        assertTrue(answer.isActive());
    }

    @Test
    void setActive_shouldSupportSoftDeletion() {

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        AttemptAnswer answer =
                new AttemptAnswer(
                        attempt, question, option);

        answer.setActive(false);

        assertFalse(answer.isActive());
    }

    @Test
    void constructor_shouldRejectNullAttempt() {

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        assertThrows(
                NullPointerException.class,
                () -> new AttemptAnswer(
                        null, question, option));
    }

    @Test
    void constructor_shouldRejectNullQuestion() {

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        assertThrows(
                NullPointerException.class,
                () -> new AttemptAnswer(
                        attempt, null, option));
    }

    @Test
    void constructor_shouldRejectNullOption() {

        assertThrows(
                NullPointerException.class,
                () -> new AttemptAnswer(
                        attempt, question, null));
    }

    @Test
    void awardedPoints_shouldPreserveOriginalResult() {

        question.setPoints(5);

        QuestionOption option =
                new QuestionOption(
                        question, "extends", true, 1);

        AttemptAnswer answer =
                new AttemptAnswer(
                        attempt, question, option);

        question.setPoints(10);
        option.setCorrect(false);

        assertEquals(5, answer.getAwardedPoints());
    }
}
