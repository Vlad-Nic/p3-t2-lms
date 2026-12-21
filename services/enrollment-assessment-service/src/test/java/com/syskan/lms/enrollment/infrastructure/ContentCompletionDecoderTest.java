package com.syskan.lms.enrollment.infrastructure;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ContentCompletionDecoderTest {
    private final ContentCompletionDecoder decoder = new ContentCompletionDecoder();
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final Instant time = Instant.parse("2026-12-20T12:00:00.123456789Z");

    @Test
    void numericAndIsoRepresentationsDeduplicateToSameId() {
        var iso = decoder.decode(record(wire("\"" + time + "\"")));
        var numeric = decoder.decode(record(wire(time.getEpochSecond() + ".123456789")));
        assertThat(iso).isEqualTo(numeric);
        assertThat(iso.learnerId()).isEqualTo(learner);
        assertThat(iso.courseId()).isEqualTo(course);
        assertThat(iso.occurredAt()).isEqualTo(time);
        assertThat(iso.traceId()).matches("[0-9a-f]{32}");
        assertThat(decoder.decode(record(wire(Long.toString(time.getEpochSecond())))).eventId())
                .isNotEqualTo(iso.eventId());
    }

    @Test
    void malformedWrongTopicAndKeyArePermanentErrors() {
        invalid(new ConsumerRecord<>("wrong", 0, 0L, learner.toString(), wire("1")));
        invalid(new ConsumerRecord<>(ContentCompletionDecoder.TOPIC, 0, 0L, "wrong", wire("1")));
        invalid(record(null));
        for (String data : new String[]{"{", "null", "[]", "", wire("1") + " {}",
                wire("1").replace(course.toString(), "1-1-1-1-1"),
                wire("1").replace(learner.toString(), "bad-uuid"),
                wire("1").replace("\"learnerId\"", "\"other\""),
                wire("1").replace("\"occurredAt\"", "\"other\""),
                wire("1").replace("\"occurredAt\":1", "\"occurredAt\":1,\"occurredAt\":2")}) {
            invalid(record(data));
        }
    }

    @Test
    void invalidTimestampsArePermanentErrors() {
        for (String value : new String[]{"null", "{}", "\"yesterday\"", "-1", "253402300800",
                "1.0000000001", "999999999999999999999999999999"}) {
            invalid(record(wire(value)));
        }
    }

    private String wire(String value) {
        return """
                {"learnerId":"%s","courseId":"%s","occurredAt":%s}
                """.formatted(learner, course, value);
    }
    private ConsumerRecord<String, String> record(String data) {
        return new ConsumerRecord<>(ContentCompletionDecoder.TOPIC, 0, 0L, learner.toString(), data);
    }
    private void invalid(ConsumerRecord<String, String> record) {
        assertThatThrownBy(() -> decoder.decode(record)).isInstanceOf(InvalidMessagingEventException.class);
    }
}
