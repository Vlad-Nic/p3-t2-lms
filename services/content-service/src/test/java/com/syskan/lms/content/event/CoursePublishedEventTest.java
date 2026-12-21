package com.syskan.lms.content.event;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.CoursePublishedEvent;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CoursePublishedEventTest {

    @Test
    void testNoArgsConstructor() {
        CoursePublishedEvent event = new CoursePublishedEvent();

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

        CoursePublishedEvent event = new CoursePublishedEvent(courseId, trainerId, occurredAt);

        assertEquals(courseId, event.getCourseId());
        assertEquals(trainerId, event.getTrainerId());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testSettersAndGetters() {
        UUID courseId = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();
        Instant occurredAt = Instant.now();

        CoursePublishedEvent event = new CoursePublishedEvent();

        event.setCourseId(courseId);
        event.setTrainerId(trainerId);
        event.setOccurredAt(occurredAt);

        assertEquals(courseId, event.getCourseId());
        assertEquals(trainerId, event.getTrainerId());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testNullValuesWithConstructor() {
        CoursePublishedEvent event = new CoursePublishedEvent(null, null, null);

        assertNull(event.getCourseId());
        assertNull(event.getTrainerId());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testSetNullValues() {
        UUID courseId = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();
        Instant occurredAt = Instant.now();

        CoursePublishedEvent event = new CoursePublishedEvent(courseId, trainerId, occurredAt);

        event.setCourseId(null);
        event.setTrainerId(null);
        event.setOccurredAt(null);

        assertNull(event.getCourseId());
        assertNull(event.getTrainerId());
        assertNull(event.getOccurredAt());
    }
}