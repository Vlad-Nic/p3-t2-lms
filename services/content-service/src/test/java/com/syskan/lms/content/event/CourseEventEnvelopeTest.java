package com.syskan.lms.content.event;

import org.junit.jupiter.api.Test;

import com.syskan.lms.content.domain.event.CourseEventEnvelope;
import com.syskan.lms.content.domain.event.CourseEventPayload;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseEventEnvelopeTest {

    @Test
    void testNoArgsConstructor() {
        CourseEventEnvelope envelope = new CourseEventEnvelope();

        assertNotNull(envelope);
        assertNull(envelope.getEventId());
        assertNull(envelope.getEventType());
        assertNull(envelope.getSchemaVersion());
        assertNull(envelope.getPayload());
    }

    @Test
    void testSettersAndGetters() {
        CourseEventPayload payload = new CourseEventPayload();
        payload.setCourseId(UUID.randomUUID());
        payload.setTrainerId(UUID.randomUUID());
        payload.setTitle("Introduction to Java");

        CourseEventEnvelope envelope = new CourseEventEnvelope();

        envelope.setEventId("evt-123");
        envelope.setEventType("CoursePublished");
        envelope.setSchemaVersion("v1");
        envelope.setPayload(payload);

        assertEquals("evt-123", envelope.getEventId());
        assertEquals("CoursePublished", envelope.getEventType());
        assertEquals("v1", envelope.getSchemaVersion());
        assertSame(payload, envelope.getPayload());
    }

    @Test
    void testSetNullValues() {
        CourseEventEnvelope envelope = new CourseEventEnvelope();

        envelope.setEventId("evt-123");
        envelope.setEventType("CoursePublished");
        envelope.setSchemaVersion("v1");
        envelope.setPayload(new CourseEventPayload());

        envelope.setEventId(null);
        envelope.setEventType(null);
        envelope.setSchemaVersion(null);
        envelope.setPayload(null);

        assertNull(envelope.getEventId());
        assertNull(envelope.getEventType());
        assertNull(envelope.getSchemaVersion());
        assertNull(envelope.getPayload());
    }

    @Test
    void testSetEmptyStrings() {
        CourseEventEnvelope envelope = new CourseEventEnvelope();

        envelope.setEventId("");
        envelope.setEventType("");
        envelope.setSchemaVersion("");

        assertEquals("", envelope.getEventId());
        assertEquals("", envelope.getEventType());
        assertEquals("", envelope.getSchemaVersion());
    }
}