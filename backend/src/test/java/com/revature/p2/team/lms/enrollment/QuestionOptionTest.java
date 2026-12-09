package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class QuestionOptionTest {

    @Test
    void persistenceCallbacks_shouldInitializeAndUpdateAuditTimestamps() {
        QuestionOption entity = BeanUtils.instantiateClass(QuestionOption.class);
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
        QuestionOption entity = new QuestionOption(question, "extends", true, 1);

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

    private final Question question =
            new Question(
                    assessment,
                    "Which keyword is used for inheritance?",
                    1);

    @Test
    void constructor_shouldSetOptionFields() {

        QuestionOption option = new QuestionOption(
                question, "extends", true, 1);

        assertSame(question, option.getQuestion());
        assertEquals("extends", option.getOptionText());
        assertTrue(option.isCorrect());
        assertEquals(1, option.getDisplayOrder());
    }

    @Test
    void constructor_shouldSupportIncorrectOption() {

        QuestionOption option = new QuestionOption(
                question, "implements", false, 2);

        assertFalse(option.isCorrect());
    }

    @Test
    void newOption_shouldBeActive() {

        QuestionOption option = new QuestionOption(
                question, "extends", true, 1);

        assertTrue(option.isActive());
    }

    @Test
    void setters_shouldUpdateOptionDetails() {

        QuestionOption option = new QuestionOption(
                question, "Original answer", false, 1);

        option.setOptionText("Updated answer");
        option.setCorrect(true);
        option.setDisplayOrder(3);

        assertEquals(
                "Updated answer", option.getOptionText());

        assertTrue(option.isCorrect());
        assertEquals(3, option.getDisplayOrder());
    }

    @Test
    void setDisplayOrder_shouldRejectInvalidValue() {

        QuestionOption option = new QuestionOption(
                question, "extends", true, 1);

        assertThrows(
                IllegalArgumentException.class,
                () -> option.setDisplayOrder(0));
    }

    @Test
    void constructor_shouldRejectInvalidDisplayOrder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new QuestionOption(
                        question, "extends", true, 0));
    }

    @Test
    void setActive_shouldSupportSoftDeletion() {

        QuestionOption option = new QuestionOption(
                question, "extends", true, 1);

        option.setActive(false);

        assertFalse(option.isActive());
    }
}
