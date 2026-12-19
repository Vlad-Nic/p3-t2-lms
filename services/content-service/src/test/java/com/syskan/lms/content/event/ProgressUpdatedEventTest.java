package com.syskan.lms.content.event;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.ProgressUpdatedEvent;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProgressUpdatedEventTest {

    private UUID learnerId;
    private UUID lessonId;
    private UUID courseId;
    private Integer progressPercent;
    private String status;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        learnerId = UUID.randomUUID();
        lessonId = UUID.randomUUID();
        courseId = UUID.randomUUID();
        progressPercent = 50;
        status = "IN_PROGRESS";
        occurredAt = Instant.now();
    }

    @Test
    void testNoArgsConstructor() {
        ProgressUpdatedEvent event = new ProgressUpdatedEvent();

        assertNotNull(event);
        assertNull(event.getLearnerId());
        assertNull(event.getLessonId());
        assertNull(event.getCourseId());
        assertNull(event.getProgressPercent());
        assertNull(event.getStatus());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testAllArgsConstructor() {
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, lessonId, courseId, progressPercent, status, occurredAt);

        assertEquals(learnerId, event.getLearnerId());
        assertEquals(lessonId, event.getLessonId());
        assertEquals(courseId, event.getCourseId());
        assertEquals(progressPercent, event.getProgressPercent());
        assertEquals(status, event.getStatus());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testSettersAndGetters() {
        ProgressUpdatedEvent event = new ProgressUpdatedEvent();

        event.setLearnerId(learnerId);
        event.setLessonId(lessonId);
        event.setCourseId(courseId);
        event.setProgressPercent(progressPercent);
        event.setStatus(status);
        event.setOccurredAt(occurredAt);

        assertEquals(learnerId, event.getLearnerId());
        assertEquals(lessonId, event.getLessonId());
        assertEquals(courseId, event.getCourseId());
        assertEquals(progressPercent, event.getProgressPercent());
        assertEquals(status, event.getStatus());
        assertEquals(occurredAt, event.getOccurredAt());
    }

    @Test
    void testNullValuesWithConstructor() {
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                null, null, null, null, null, null);

        assertNull(event.getLearnerId());
        assertNull(event.getLessonId());
        assertNull(event.getCourseId());
        assertNull(event.getProgressPercent());
        assertNull(event.getStatus());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testSetNullValues() {
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, lessonId, courseId, progressPercent, status, occurredAt);

        event.setLearnerId(null);
        event.setLessonId(null);
        event.setCourseId(null);
        event.setProgressPercent(null);
        event.setStatus(null);
        event.setOccurredAt(null);

        assertNull(event.getLearnerId());
        assertNull(event.getLessonId());
        assertNull(event.getCourseId());
        assertNull(event.getProgressPercent());
        assertNull(event.getStatus());
        assertNull(event.getOccurredAt());
    }

    @Test
    void testProgressPercentBoundaryValues() {
        ProgressUpdatedEvent event = new ProgressUpdatedEvent(
                learnerId, lessonId, courseId, 0, "NOT_STARTED", occurredAt);
        assertEquals(0, event.getProgressPercent());
        assertEquals("NOT_STARTED", event.getStatus());

        event.setProgressPercent(100);
        event.setStatus("COMPLETED");
        assertEquals(100, event.getProgressPercent());
        assertEquals("COMPLETED", event.getStatus());
    }
}