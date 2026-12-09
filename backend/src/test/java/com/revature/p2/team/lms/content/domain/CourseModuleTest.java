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

// Lives in the same package as CourseModule so the protected constructor
// and the @PrePersist / @PreUpdate callbacks are accessible.
class CourseModuleTest {

    @Test
    void protectedNoArgConstructor_createsEmptyModule() {
        CourseModule module = new CourseModule();

        assertNull(module.getId());
        assertNull(module.getCourseId());
        assertNull(module.getTitle());
        assertNull(module.getDescription());
        assertNull(module.getPosition());
        assertNotNull(module.getLessons());
        assertTrue(module.getLessons().isEmpty());
        assertNull(module.getCreatedBy());
        assertNull(module.getCreatedAt());
        assertNull(module.getUpdatedAt());
    }

    @Test
    void parameterizedConstructor_setsAllFields() {
        CourseModule module = new CourseModule(10L, "Module 1", "First module", 2, 7L);

        assertNull(module.getId());
        assertEquals(10L, (long) module.getCourseId());
        assertEquals("Module 1", module.getTitle());
        assertEquals("First module", module.getDescription());
        assertEquals(2, (int) module.getPosition());
        assertEquals(7L, (long) module.getCreatedBy());
        assertNotNull(module.getLessons());
        assertTrue(module.getLessons().isEmpty());
        // Audit timestamps are only populated by the JPA lifecycle callbacks
        assertNull(module.getCreatedAt());
        assertNull(module.getUpdatedAt());
    }

    @Test
    void setters_updateFields() {
        CourseModule module = new CourseModule();

        module.setCourseId(99L);
        module.setTitle("New title");
        module.setDescription("New description");
        module.setPosition(5);

        assertEquals(99L, (long) module.getCourseId());
        assertEquals("New title", module.getTitle());
        assertEquals("New description", module.getDescription());
        assertEquals(5, (int) module.getPosition());
    }

    @Test
    void lessons_listIsMutable() {
        CourseModule module = new CourseModule();
        Lesson lesson = mock(Lesson.class);

        module.getLessons().add(lesson);

        assertEquals(1, module.getLessons().size());
        assertSame(lesson, module.getLessons().get(0));
    }

    @Test
    void onCreate_setsCreatedAtAndUpdatedAtToSameInstant() {
        CourseModule module = new CourseModule();
        Instant before = Instant.now();

        module.onCreate();

        Instant after = Instant.now();
        assertNotNull(module.getCreatedAt());
        assertNotNull(module.getUpdatedAt());
        assertEquals(module.getCreatedAt(), module.getUpdatedAt());
        assertFalse(module.getCreatedAt().isBefore(before));
        assertFalse(module.getCreatedAt().isAfter(after));
    }

    @Test
    void onUpdate_refreshesUpdatedAtAndLeavesCreatedAtUntouched() throws InterruptedException {
        CourseModule module = new CourseModule();
        module.onCreate();
        Instant createdAt = module.getCreatedAt();
        Instant firstUpdatedAt = module.getUpdatedAt();

        Thread.sleep(5); // ensure the clock advances
        module.onUpdate();

        assertEquals(createdAt, module.getCreatedAt());
        assertTrue(module.getUpdatedAt().isAfter(firstUpdatedAt));
    }

    @Test
    void onUpdate_withoutPriorCreate_stillSetsUpdatedAt() {
        CourseModule module = new CourseModule();

        module.onUpdate();

        assertNotNull(module.getUpdatedAt());
        assertNull(module.getCreatedAt());
    }
}