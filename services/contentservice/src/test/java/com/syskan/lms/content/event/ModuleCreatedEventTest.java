package com.syskan.lms.content.event;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.ModuleCreatedEvent;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ModuleCreatedEventTest {

    private UUID moduleId;
    private UUID courseId;
    private String title;
    private Integer position;
    private UUID createdBy;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        moduleId = UUID.randomUUID();
        courseId = UUID.randomUUID();
        title = "Getting Started";
        position = 1;
        createdBy = UUID.randomUUID();
        occurredAt = Instant.now();
    }

    @Test
    void testNoArgsConstructor() {
        ModuleCreatedEvent event = new ModuleCreatedEvent();

        assertNotNull(event);
        assertNull(event.getModuleId());
        assertNull(event.getCourseId());
        assertNull(event.getTitle());
        assertNull(event.getPosition());
        assertNull(event.getCreatedBy());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testAllArgsConstructor() {
        ModuleCreatedEvent event = new ModuleCreatedEvent(
                moduleId, courseId, title, position, createdBy, occurredAt);

        assertEquals(moduleId, event.getModuleId());
        assertEquals(courseId, event.getCourseId());
        assertEquals(title, event.getTitle());
        assertEquals(position, event.getPosition());
        assertEquals(createdBy, event.getCreatedBy());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testSettersAndGetters() {
        ModuleCreatedEvent event = new ModuleCreatedEvent();

        event.setModuleId(moduleId);
        event.setCourseId(courseId);
        event.setTitle(title);
        event.setPosition(position);
        event.setCreatedBy(createdBy);
        event.setOccurredAt(occurredAt);

        assertEquals(moduleId, event.getModuleId());
        assertEquals(courseId, event.getCourseId());
        assertEquals(title, event.getTitle());
        assertEquals(position, event.getPosition());
        assertEquals(createdBy, event.getCreatedBy());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testNullValuesWithConstructor() {
        ModuleCreatedEvent event = new ModuleCreatedEvent(
                null, null, null, null, null, null);

        assertNull(event.getModuleId());
        assertNull(event.getCourseId());
        assertNull(event.getTitle());
        assertNull(event.getPosition());
        assertNull(event.getCreatedBy());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testSetNullValues() {
        ModuleCreatedEvent event = new ModuleCreatedEvent(
                moduleId, courseId, title, position, createdBy, occurredAt);

        event.setModuleId(null);
        event.setCourseId(null);
        event.setTitle(null);
        event.setPosition(null);
        event.setCreatedBy(null);
        event.setOccurredAt(null);

        assertNull(event.getModuleId());
        assertNull(event.getCourseId());
        assertNull(event.getTitle());
        assertNull(event.getPosition());
        assertNull(event.getCreatedBy());
        assertNull(event.getOccurredAt());
    }
}