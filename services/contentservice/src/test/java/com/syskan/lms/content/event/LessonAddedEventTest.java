package com.syskan.lms.content.event;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.LessonAddedEvent;

import org.junit.jupiter.api.BeforeEach;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LessonAddedEventTest {

    private UUID lessonId;
    private UUID moduleId;
    private String title;
    private Integer position;
    private boolean required;
    private UUID createdBy;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        lessonId = UUID.randomUUID();
        moduleId = UUID.randomUUID();
        title = "Introduction to Java";
        position = 1;
        required = true;
        createdBy = UUID.randomUUID();
        occurredAt = Instant.now();
    }

    @Test
    void testNoArgsConstructor() {
        LessonAddedEvent event = new LessonAddedEvent();
        assertNotNull(event);
        assertNull(event.getLessonId());
        assertNull(event.getModuleId());
        assertNull(event.getTitle());
        assertNull(event.getPosition());
        assertFalse(event.isRequired());
        assertNull(event.getCreatedBy());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testAllArgsConstructor() {
        LessonAddedEvent event = new LessonAddedEvent(
                lessonId, moduleId, title, position, required, createdBy, occurredAt);

        assertEquals(lessonId, event.getLessonId());
        assertEquals(moduleId, event.getModuleId());
        assertEquals(title, event.getTitle());
        assertEquals(position, event.getPosition());
        assertTrue(event.isRequired());
        assertEquals(createdBy, event.getCreatedBy());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testSettersAndGetters() {
        LessonAddedEvent event = new LessonAddedEvent();

        event.setLessonId(lessonId);
        event.setModuleId(moduleId);
        event.setTitle(title);
        event.setPosition(position);
        event.setRequired(required);
        event.setCreatedBy(createdBy);
        event.setOccurredAt(occurredAt);

        assertEquals(lessonId, event.getLessonId());
        assertEquals(moduleId, event.getModuleId());
        assertEquals(title, event.getTitle());
        assertEquals(position, event.getPosition());
        assertTrue(event.isRequired());
        assertEquals(createdBy, event.getCreatedBy());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testRequiredFalse() {
        LessonAddedEvent event = new LessonAddedEvent(
                lessonId, moduleId, title, position, false, createdBy, occurredAt);
        assertFalse(event.isRequired());
    }

    @Test
    void testNullValuesWithConstructor() {
        LessonAddedEvent event = new LessonAddedEvent(
                null, null, null, null, false, null, null);

        assertNull(event.getLessonId());
        assertNull(event.getModuleId());
        assertNull(event.getTitle());
        assertNull(event.getPosition());
        assertFalse(event.isRequired());
        assertNull(event.getCreatedBy());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testSetNullValues() {
        LessonAddedEvent event = new LessonAddedEvent(
                lessonId, moduleId, title, position, true, createdBy, occurredAt);

        event.setLessonId(null);
        event.setModuleId(null);
        event.setTitle(null);
        event.setPosition(null);
        event.setRequired(false);
        event.setCreatedBy(null);
        event.setOccurredAt(null);

        assertNull(event.getLessonId());
        assertNull(event.getModuleId());
        assertNull(event.getTitle());
        assertNull(event.getPosition());
        assertFalse(event.isRequired());
        assertNull(event.getCreatedBy());
        assertNull(event.getOccurredAt());
    }
}