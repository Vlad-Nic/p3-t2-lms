package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.MessagingEventType;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class CourseReplyDecoderTest {
    private final CourseReplyDecoder decoder = new CourseReplyDecoder();
    private final UUID event = UUID.randomUUID(), saga = UUID.randomUUID();
    private final UUID enrollment = UUID.randomUUID(), course = UUID.randomUUID();
    private final String trace = "4bf92f3577b34da6a3ce929d0e0e4736";

    @Test
    void decodesValidatedAndRejectedReplies() {
        var accepted = decoder.decode(record(valid("CourseValidated")));
        assertThat(accepted.eventId()).isEqualTo(event);
        assertThat(accepted.eventType()).isEqualTo(MessagingEventType.COURSE_VALIDATED);
        assertThat(accepted.sagaId()).isEqualTo(saga);
        assertThat(accepted.enrollmentId()).isEqualTo(enrollment);
        assertThat(accepted.courseId()).isEqualTo(course);
        assertThat(accepted.traceId()).isEqualTo(trace);
        assertThat(accepted.occurredAt()).isEqualTo(Instant.parse("2026-12-19T12:00:00Z"));
        assertThat(accepted.reason()).isNull();

        var rejected = decoder.decode(record(valid("CourseRejected")));
        assertThat(rejected.eventType()).isEqualTo(MessagingEventType.COURSE_REJECTED);
        assertThat(rejected.reason()).isEqualTo("COURSE_NOT_PUBLISHED");
    }

    @Test
    void rejectsMalformedAndNonObjectJson() {
        invalid(record("{"));
        invalid(record(""));
        invalid(record("null"));
        invalid(record("[]"));
        invalid(record(valid("CourseValidated") + " {}"));
        invalid(record(valid("CourseValidated").replace("\"schemaVersion\":1",
                "\"schemaVersion\":1,\"schemaVersion\":2")));
    }

    @Test
    void rejectsWrongTopicAndTombstone() {
        invalid(new ConsumerRecord<>("wrong-topic", 0, 0L, enrollment.toString(), valid("CourseValidated")));
        invalid(record(null));
    }

    @Test
    void rejectsInvalidSchemaVersionAndType() {
        String good = valid("CourseValidated");
        invalid(record(good.replace("\"schemaVersion\":1", "\"schemaVersion\":2")));
        invalid(record(good.replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\"")));
        invalid(record(good.replace("\"schemaVersion\":1", "\"schemaVersion\":1.0")));
        invalid(record(valid("AssessmentGraded")));
        invalid(record(valid(" ")));
    }

    @Test
    void rejectsInvalidIdentifiersTimesAndPayloads() {
        String good = valid("CourseValidated");
        invalid(record(good.replace(event.toString(), "bad-uuid")));
        invalid(record(good.replace(saga.toString(), "1-1-1-1-1")));
        invalid(record(good.replace(course.toString(), "")));
        invalid(record(good.replace("2026-12-19T12:00:00Z", "yesterday")));
        invalid(record(good.replace(trace, "")));
        invalid(record(good.replace("\"payload\":{", "\"payload\":null,\"other\":{")));
        invalid(record(valid("CourseRejected").replace("COURSE_NOT_PUBLISHED", " ")));
    }

    @Test
    void rejectsMissingOrMismatchedPartitionKey() {
        invalid(new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 0, 0L,
                UUID.randomUUID().toString(), valid("CourseValidated")));
        invalid(new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 0, 0L, null, valid("CourseValidated")));
    }

    private ConsumerRecord<String, String> record(String data) {
        return new ConsumerRecord<>(CourseReplyDecoder.TOPIC, 0, 0L, enrollment.toString(), data);
    }

    private void invalid(ConsumerRecord<String, String> record) {
        assertThatThrownBy(() -> decoder.decode(record)).isInstanceOf(InvalidMessagingEventException.class);
    }

    private String valid(String type) {
        return """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,
                 "occurredAt":"2026-12-19T12:00:00Z","traceId":"%s",
                 "payload":{"sagaId":"%s","enrollmentId":"%s","courseId":"%s",
                 "reason":"COURSE_NOT_PUBLISHED"}}
                """.formatted(event, type, trace, saga, enrollment, course);
    }
}
