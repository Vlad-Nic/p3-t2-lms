package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.ContentCompletion;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.DateTimeException;
import java.util.UUID;

@Component
public class ContentCompletionDecoder {
    public static final String TOPIC = "content.course.completed";
    private static final Instant MAX_TIME = Instant.parse("9999-12-31T23:59:59.999999Z");
    private final JsonMapper json = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    public ContentCompletion decode(ConsumerRecord<String, String> record) {
        if (!TOPIC.equals(record.topic()) || record.value() == null) {
            throw new InvalidMessagingEventException("Invalid completion topic or null message");
        }
        JsonNode root;
        try {
            root = json.readTree(record.value());
        } catch (JacksonException ex) {
            throw new InvalidMessagingEventException("Malformed completion JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InvalidMessagingEventException("Completion must be a JSON object");
        }
        UUID learner = uuid(root, "learnerId");
        UUID course = uuid(root, "courseId");
        if (!learner.toString().equals(record.key())) {
            throw new InvalidMessagingEventException("Kafka key does not match learnerId");
        }
        Instant time = timestamp(root.path("occurredAt"));
        // The current M3 event has no eventId or traceId. Use a stable,
        // namespaced fingerprint of its normalized business fields; duplicates
        // with different timestamps are independently guarded by enrollment state.
        UUID id = UUID.nameUUIDFromBytes((TOPIC + "|" + learner + "|" + course + "|" + time)
                .getBytes(StandardCharsets.UTF_8));
        return new ContentCompletion(id, learner, course, time, id.toString().replace("-", ""));
    }

    private static UUID uuid(JsonNode root, String field) {
        String raw = root.path(field).asText("");
        try {
            UUID id = UUID.fromString(raw);
            if (id.toString().equals(raw)) return id;
        } catch (IllegalArgumentException ex) {
            // Normalize bad identifiers to a permanent wire error.
        }
        throw new InvalidMessagingEventException("Invalid UUID: " + field);
    }

    private static Instant timestamp(JsonNode node) {
        try {
            Instant time;
            if (node.isTextual()) {
                time = Instant.parse(node.asText());
            } else if (node.isNumber()) {
                // Jackson JavaTime may encode Instant as epoch seconds plus nanos.
                // Do not treat an integer as epoch milliseconds.
                BigDecimal value = node.decimalValue().stripTrailingZeros();
                if (value.scale() > 9 || value.signum() < 0
                        || value.compareTo(BigDecimal.valueOf(MAX_TIME.getEpochSecond() + 1)) >= 0) {
                    throw new InvalidMessagingEventException("Numeric completion timestamp out of range");
                }
                long seconds = value.setScale(0, RoundingMode.FLOOR).longValueExact();
                int nanos = value.subtract(BigDecimal.valueOf(seconds)).movePointRight(9).intValueExact();
                time = Instant.ofEpochSecond(seconds, nanos);
            } else {
                throw new InvalidMessagingEventException("Missing completion timestamp");
            }
            if (time.isBefore(Instant.EPOCH) || time.isAfter(MAX_TIME)) {
                throw new InvalidMessagingEventException("Completion timestamp out of range");
            }
            return time;
        } catch (DateTimeException | ArithmeticException ex) {
            throw new InvalidMessagingEventException("Invalid completion timestamp");
        }
    }
}
