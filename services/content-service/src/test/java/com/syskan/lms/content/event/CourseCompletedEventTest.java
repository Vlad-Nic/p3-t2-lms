package com.syskan.lms.content.event;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.CourseCompletedEvent;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseCompletedEventTest {

    private UUID learnerId;
    private UUID courseId;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        learnerId = UUID.randomUUID();
        courseId = UUID.randomUUID();
        occurredAt = Instant.now();
    }

    @Test
    void testNoArgsConstructor() {
        CourseCompletedEvent event = new CourseCompletedEvent();

        assertNotNull(event);
        assertNull(event.getLearnerId());
        assertNull(event.getCourseId());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testAllArgsConstructor() {
        CourseCompletedEvent event = new CourseCompletedEvent(
                learnerId, courseId, occurredAt);

        assertEquals(learnerId, event.getLearnerId());
        assertEquals(courseId, event.getCourseId());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testSettersAndGetters() {
        CourseCompletedEvent event = new CourseCompletedEvent();

        event.setLearnerId(learnerId);
        event.setCourseId(courseId);
        event.setOccurredAt(occurredAt);

        assertEquals(learnerId, event.getLearnerId());
        assertEquals(courseId, event.getCourseId());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testNullValuesWithConstructor() {
        CourseCompletedEvent event = new CourseCompletedEvent(null, null, null);

        assertNull(event.getLearnerId());
        assertNull(event.getCourseId());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testSetNullValues() {
        CourseCompletedEvent event = new CourseCompletedEvent(
                learnerId, courseId, occurredAt);

        event.setLearnerId(null);
        event.setCourseId(null);
        event.setOccurredAt(null);

        assertNull(event.getLearnerId());
        assertNull(event.getCourseId());
        assertNull(event.getOccurredAt());
    }
}