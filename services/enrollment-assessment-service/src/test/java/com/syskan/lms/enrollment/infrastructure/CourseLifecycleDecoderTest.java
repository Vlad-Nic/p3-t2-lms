package com.syskan.lms.enrollment.infrastructure;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class CourseLifecycleDecoderTest {
    private final CourseLifecycleDecoder decoder = new CourseLifecycleDecoder();
    private final UUID event = UUID.randomUUID(), course = UUID.randomUUID();
    private final String time = "2026-12-20T12:00:00Z";

    @Test
    void acceptsArchiveAndPublishEvents() {
        var archived = decoder.decode(record(wire("CourseArchived")));
        assertThat(archived.eventId()).isEqualTo(event);
        assertThat(archived.courseId()).isEqualTo(course);
        assertThat(archived.occurredAt()).isEqualTo(Instant.parse(time));
        assertThat(archived.traceId()).isEqualTo("trace");
        assertThat(archived.eventType()).isEqualTo("CourseArchived");
        assertThat(decoder.decode(record(wire("CoursePublished"))).eventType()).isEqualTo("CoursePublished");
    }

    @Test
    void rejectsMalformedAndMismatchedMessages() {
        String good = wire("CourseArchived");
        invalid(new ConsumerRecord<>("wrong", 0, 0L, course.toString(), good));
        invalid(new ConsumerRecord<>(CourseLifecycleDecoder.TOPIC, 0, 0L, null, good));
        invalid(record(null));
        for (String bad : new String[]{"{", "null", "[]", "", good + " {}",
                good.replace("\"schemaVersion\":1", "\"schemaVersion\":2"),
                good.replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\""),
                good.replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schemaVersion\":2"),
                wire("CourseDeleted"), good.replace("CourseArchived", " "),
                good.replace(event.toString(), "bad-uuid"),
                good.replace(event.toString(), "1-1-1-1-1"),
                good.replace(course.toString(), ""), good.replace(time, "yesterday"),
                good.replace(time, "1969-12-31T23:59:59Z"),
                good.replace(time, "+10000-01-01T00:00:00Z"),
                good.replace("\"trace\"", "\"\""), good.replace("\"trace\"", "5")}) {
            invalid(record(bad));
        }
    }

    private String wire(String type) {
        return """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,"occurredAt":"%s",
                "traceId":"trace","payload":{"courseId":"%s"}}
                """.formatted(event, type, time, course);
    }

    private ConsumerRecord<String, String> record(String data) {
        return new ConsumerRecord<>(CourseLifecycleDecoder.TOPIC, 0, 0L, course.toString(), data);
    }

    private void invalid(ConsumerRecord<String, String> data) {
        assertThatThrownBy(() -> decoder.decode(data)).isInstanceOf(InvalidMessagingEventException.class);
    }
}
