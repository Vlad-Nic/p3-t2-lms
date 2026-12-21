package com.syskan.lms.content.event;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.CourseEventPayload;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseEventPayloadTest {

    @Test
    void testNoArgsConstructor() {
        CourseEventPayload payload = new CourseEventPayload();

        assertNotNull(payload);
        assertNull(payload.getCourseId());
        assertNull(payload.getTrainerId());
        assertNull(payload.getTitle());
    }

    @Test
    void testSettersAndGetters() {
        UUID courseId = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();
        String title = "Introduction to Java";

        CourseEventPayload payload = new CourseEventPayload();

        payload.setCourseId(courseId);
        payload.setTrainerId(trainerId);
        payload.setTitle(title);

        assertEquals(courseId, payload.getCourseId());
        assertEquals(trainerId, payload.getTrainerId());
        assertEquals(title, payload.getTitle());
    }

    @Test
    void testSetNullValues() {
        CourseEventPayload payload = new CourseEventPayload();

        payload.setCourseId(UUID.randomUUID());
        payload.setTrainerId(UUID.randomUUID());
        payload.setTitle("Some Title");

        payload.setCourseId(null);
        payload.setTrainerId(null);
        payload.setTitle(null);

        assertNull(payload.getCourseId());
        assertNull(payload.getTrainerId());
        assertNull(payload.getTitle());
    }

    @Test
    void testSetEmptyTitle() {
        CourseEventPayload payload = new CourseEventPayload();

        payload.setTitle("");

        assertEquals("", payload.getTitle());
    }
}