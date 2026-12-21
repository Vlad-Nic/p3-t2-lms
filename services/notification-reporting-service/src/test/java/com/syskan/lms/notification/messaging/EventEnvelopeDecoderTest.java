package com.syskan.lms.notification.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

class EventEnvelopeDecoderTest {

    private final EventEnvelopeDecoder decoder = new EventEnvelopeDecoder();
    private final UUID eventId = UUID.randomUUID();
    private final UUID learner = UUID.randomUUID();
    private final UUID course = UUID.randomUUID();

    @Test
    void decodesHandledEventsKeyedByTheirPartitionField() {
        LmsEvent confirmed = decoder.decode(record(learner, Events.envelope(eventId, "EnrollmentConfirmed",
                Map.of("learnerId", learner, "courseId", course, "enrollmentId", UUID.randomUUID())))).orElseThrow();
        assertThat(confirmed.eventId()).isEqualTo(eventId);
        assertThat(confirmed.eventType()).isEqualTo("EnrollmentConfirmed");
        assertThat(confirmed.uuid("courseId")).isEqualTo(course);

        LmsEvent review = decoder.decode(record(course, Events.envelope(eventId, "ReviewCreated",
                Map.of("courseId", course, "rating", 4)))).orElseThrow();
        assertThat(review.optionalText("rating")).isEqualTo("4");
        assertThat(review.optionalText("comment")).isNull();
        assertThat(review.text("courseId")).isEqualTo(course.toString());
    }

    @Test
    void ignoresEventTypesThisServiceDoesNotHandle() {
        assertThat(decoder.decode(record(learner, Events.envelope(eventId, "EnrollmentRequested",
                Map.of("learnerId", learner))))).isEmpty();
        assertThat(decoder.decode(record(learner, "{\"payload\":{}}"))).isEmpty();
    }

    @Test
    void rejectsUnreadableMessages() {
        assertInvalid(record(learner, null), "Null message");
        assertInvalid(record(learner, "{oops"), "Malformed event JSON");
        assertInvalid(record(learner, "[]"), "Event must be a JSON object");
    }

    @Test
    void rejectsContractViolations() {
        String ok = Events.envelope(eventId, "EnrollmentRejected", Map.of("learnerId", learner, "courseId", course));
        assertInvalid(record(learner, ok.replace("\"schemaVersion\":1", "\"schemaVersion\":2")), "Unsupported schema version");
        assertInvalid(record(learner, ok.replaceAll("\"payload\":\\{.*}}$", "\"payload\":[]}")),
                "Event payload must be an object");
        assertInvalid(record(UUID.randomUUID(), ok), "Kafka key does not match learnerId");
        assertInvalid(record(learner, Events.envelope(eventId, "EnrollmentRejected", Map.of("courseId", course))),
                "Missing or invalid learnerId");
        assertInvalid(record(learner, ok.replace(eventId.toString(), "nope")), "Invalid eventId");
    }

    @Test
    void rejectsEdgeCaseValues() {
        String ok = Events.envelope(eventId, "EnrollmentRejected", Map.of("learnerId", learner, "courseId", course));
        assertThatThrownBy(() -> decoder.decode(record(learner, ""))).isInstanceOf(InvalidEventException.class);
        assertInvalid(record(learner, ok.replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\"")),
                "Unsupported schema version");
        assertInvalid(record(learner, ok.replace("\"learnerId\":\"" + learner + "\"", "\"learnerId\":\"  \"")),
                "Missing or invalid learnerId");
    }

    @Test
    void optionalFieldsTreatNullAndObjectsAsMissing() {
        LmsEvent event = decoder.decode(record(learner, Events.envelope(eventId, "EnrollmentRejected",
                Map.of("learnerId", learner, "courseId", course)).replace("\"payload\":{",
                "\"payload\":{\"reason\":null,\"details\":{\"a\":1},"))).orElseThrow();

        assertThat(event.optionalText("reason")).isNull();
        assertThat(event.optionalText("details")).isNull();
    }

    private void assertInvalid(ConsumerRecord<String, String> record, String message) {
        assertThatThrownBy(() -> decoder.decode(record)).isInstanceOf(InvalidEventException.class).hasMessage(message);
    }

    private static ConsumerRecord<String, String> record(UUID key, String value) {
        return new ConsumerRecord<>("lms.enrollment.events", 0, 0L, key.toString(), value);
    }
}
