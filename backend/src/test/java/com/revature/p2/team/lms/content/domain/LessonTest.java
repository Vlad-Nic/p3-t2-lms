package com.revature.p2.team.lms.content.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

// Lives in the same package as Lesson so the protected constructor
// and the @PrePersist / @PreUpdate callbacks are accessible.
class LessonTest {

    @Test
    void protectedNoArgConstructor_setsDefaults() {
        Lesson lesson = new Lesson();

        assertNull(lesson.getId());
        assertNull(lesson.getModule());
        assertNull(lesson.getTitle());
        assertNull(lesson.getDescription());
        assertNull(lesson.getPosition());
        assertTrue(lesson.isRequired(), "required defaults to true");
        assertNotNull(lesson.getResources());
        assertTrue(lesson.getResources().isEmpty());
        assertNull(lesson.getCreatedBy());
        assertNull(lesson.getCreatedAt());
        assertNull(lesson.getUpdatedAt());
    }

    @Test
    void parameterizedConstructor_setsAllFields() {
        CourseModule module = mock(CourseModule.class);

        Lesson lesson = new Lesson(module, "Intro", "First lesson", 2, false, 7L);

        assertNull(lesson.getId());
        assertSame(module, lesson.getModule());
        assertEquals("Intro", lesson.getTitle());
        assertEquals("First lesson", lesson.getDescription());
        assertEquals(2, (int) lesson.getPosition());
        assertFalse(lesson.isRequired());
        assertEquals(7L, (long) lesson.getCreatedBy());
        assertNotNull(lesson.getResources());
        assertTrue(lesson.getResources().isEmpty());
        // Audit timestamps are only populated by the JPA lifecycle callbacks
        assertNull(lesson.getCreatedAt());
        assertNull(lesson.getUpdatedAt());
    }

    @Test
    void parameterizedConstructor_requiredTrue() {
        Lesson lesson = new Lesson(mock(CourseModule.class), "T", "D", 1, true, 1L);

        assertTrue(lesson.isRequired());
    }

    @Test
    void setters_updateFields() {
        Lesson lesson = new Lesson();
        CourseModule module = mock(CourseModule.class);

        lesson.setModule(module);
        lesson.setTitle("New title");
        lesson.setDescription("New description");
        lesson.setPosition(5);
        lesson.setRequired(false);

        assertSame(module, lesson.getModule());
        assertEquals("New title", lesson.getTitle());
        assertEquals("New description", lesson.getDescription());
        assertEquals(5, (int) lesson.getPosition());
        assertFalse(lesson.isRequired());

        lesson.setRequired(true);
        assertTrue(lesson.isRequired());
    }

    @Test
    void resources_listIsMutable() {
        Lesson lesson = new Lesson();
        LearningResource resource = mock(LearningResource.class);

        lesson.getResources().add(resource);

        assertEquals(1, lesson.getResources().size());
        assertSame(resource, lesson.getResources().get(0));
    }

    @Test
    void onCreate_setsCreatedAtAndUpdatedAtToSameInstant() {
        Lesson lesson = new Lesson();
        Instant before = Instant.now();

        lesson.onCreate();

        Instant after = Instant.now();
        assertNotNull(lesson.getCreatedAt());
        assertNotNull(lesson.getUpdatedAt());
        assertEquals(lesson.getCreatedAt(), lesson.getUpdatedAt());
        assertFalse(lesson.getCreatedAt().isBefore(before));
        assertFalse(lesson.getCreatedAt().isAfter(after));
    }

    @Test
    void onUpdate_refreshesUpdatedAtAndLeavesCreatedAtUntouched() throws InterruptedException {
        Lesson lesson = new Lesson();
        lesson.onCreate();
        Instant createdAt = lesson.getCreatedAt();
        Instant firstUpdatedAt = lesson.getUpdatedAt();

        Thread.sleep(5); // ensure the clock advances
        lesson.onUpdate();

        assertEquals(createdAt, lesson.getCreatedAt());
        assertTrue(lesson.getUpdatedAt().isAfter(firstUpdatedAt));
    }

    @Test
    void onUpdate_withoutPriorCreate_stillSetsUpdatedAt() {
        Lesson lesson = new Lesson();

        lesson.onUpdate();

        assertNotNull(lesson.getUpdatedAt());
        assertNull(lesson.getCreatedAt());
    }
}