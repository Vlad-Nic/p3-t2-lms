package com.syskan.lms.review.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

class EnrollmentEventDecoderTest {

    private static final String LEARNER = "30000000-0000-4000-8000-000000000001";
    private static final String ENROLLMENT = "40000000-0000-4000-8000-000000000001";
    private static final String COURSE = "21000000-0000-4000-8000-000000000001";
    private static final String EVENT = "7f3c2a1e-1b2d-4c3f-9a10-0a1b2c3d4e5f";

    private final EnrollmentEventDecoder decoder = new EnrollmentEventDecoder();

    @Test
    void decodesEnrollmentCompleted() {
        EnrollmentCompleted event = decoder.decode(record(LEARNER, completed(payload()))).orElseThrow();

        assertThat(event.eventId()).isEqualTo(UUID.fromString(EVENT));
        assertThat(event.enrollmentId()).isEqualTo(UUID.fromString(ENROLLMENT));
        assertThat(event.learnerId()).isEqualTo(UUID.fromString(LEARNER));
        assertThat(event.courseId()).isEqualTo(UUID.fromString(COURSE));
        assertThat(event.completedAt()).isEqualTo(Instant.parse("2026-12-20T15:30:00.123456Z"));
        assertThat(event.traceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void ignoresOtherEnrollmentEvents() {
        String confirmed = completed(payload()).replace("EnrollmentCompleted", "EnrollmentConfirmed");

        assertThat(decoder.decode(record(LEARNER, confirmed))).isEmpty();
        assertThat(decoder.decode(record(LEARNER, "{\"payload\":{}}"))).isEmpty();
    }

    @Test
    void rejectsUnreadableMessages() {
        assertInvalid(record(LEARNER, null), "Null message");
        assertInvalid(record(LEARNER, "{not json"), "Malformed event JSON");
        assertInvalid(record(LEARNER, "[1,2]"), "Event must be a JSON object");
        assertInvalid(record(LEARNER, ""), "Event must be a JSON object");
    }

    @Test
    void rejectsWrongSchemaVersion() {
        assertInvalid(record(LEARNER, completed(payload()).replace("\"schemaVersion\":1", "\"schemaVersion\":2")),
                "Unsupported schema version");
        assertInvalid(record(LEARNER, completed(payload()).replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\"")),
                "Unsupported schema version");
    }

    @Test
    void rejectsBadPayloads() {
        assertInvalid(record(LEARNER, completed("\"oops\"")), "Event payload must be an object");
        assertInvalid(record("someone-else", completed(payload())), "Kafka key does not match learnerId");
        assertInvalid(record(LEARNER, completed(payload().replace("\"learnerId\":\"" + LEARNER + "\",", ""))),
                "Missing or invalid learnerId");
        assertInvalid(record(LEARNER, completed(payload().replace("\"learnerId\":\"" + LEARNER + "\"", "\"learnerId\":\" \""))),
                "Missing or invalid learnerId");
        assertInvalid(record(LEARNER, completed(payload().replace(ENROLLMENT, "not-a-uuid"))), "Invalid enrollmentId");
        assertInvalid(record(LEARNER, completed(payload().replace("\"courseId\":\"" + COURSE + "\"", "\"courseId\":7"))),
                "Missing or invalid courseId");
        assertInvalid(record(LEARNER, completed(payload().replace("2026-12-20T15:30:00.123456Z", "yesterday"))),
                "Invalid completedAt");
        assertInvalid(record(LEARNER, completed(payload()).replace(EVENT, "bad")), "Invalid eventId");
    }

    private void assertInvalid(ConsumerRecord<String, String> record, String message) {
        assertThatThrownBy(() -> decoder.decode(record))
                .isInstanceOf(InvalidEventException.class)
                .hasMessage(message);
    }

    private static String payload() {
        return "{\"enrollmentId\":\"" + ENROLLMENT + "\",\"learnerId\":\"" + LEARNER + "\",\"courseId\":\"" + COURSE
                + "\",\"completedAt\":\"2026-12-20T15:30:00.123456Z\"}";
    }

    private static String completed(String payload) {
        return "{\"eventId\":\"" + EVENT + "\",\"eventType\":\"EnrollmentCompleted\",\"schemaVersion\":1,"
                + "\"occurredAt\":\"2026-12-20T15:30:01Z\",\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\","
                + "\"payload\":" + payload + "}";
    }

    private static ConsumerRecord<String, String> record(String key, String value) {
        return new ConsumerRecord<>(EnrollmentEventDecoder.TOPIC, 0, 0L, key, value);
    }
}
