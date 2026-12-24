package com.syskan.lms.content.event;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.CourseArchivedEvent;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseArchivedEventTest {

    @Test
    void testNoArgsConstructor() {
        CourseArchivedEvent event = new CourseArchivedEvent();

        assertNotNull(event);
        assertNull(event.getCourseId());
        assertNull(event.getTrainerId());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testAllArgsConstructor() {
        UUID courseId = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();
        Instant occurredAt = Instant.now();

        CourseArchivedEvent event = new CourseArchivedEvent(courseId, trainerId, occurredAt);

        assertEquals(courseId, event.getCourseId());
        assertEquals(trainerId, event.getTrainerId());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testSettersAndGetters() {
        UUID courseId = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();
        Instant occurredAt = Instant.now();

        CourseArchivedEvent event = new CourseArchivedEvent();

        event.setCourseId(courseId);
        event.setTrainerId(trainerId);
        event.setOccurredAt(occurredAt);

        assertEquals(courseId, event.getCourseId());
        assertEquals(trainerId, event.getTrainerId());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testNullValuesWithConstructor() {
        CourseArchivedEvent event = new CourseArchivedEvent(null, null, null);

        assertNull(event.getCourseId());
        assertNull(event.getTrainerId());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testSetNullValues() {
        UUID courseId = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();
        Instant occurredAt = Instant.now();

        CourseArchivedEvent event = new CourseArchivedEvent(courseId, trainerId, occurredAt);

        event.setCourseId(null);
        event.setTrainerId(null);
        event.setOccurredAt(null);

        assertNull(event.getCourseId());
        assertNull(event.getTrainerId());
        assertNull(event.getOccurredAt());
    }
}