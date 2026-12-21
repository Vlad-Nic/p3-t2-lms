package com.syskan.lms.review.messaging;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EnrollmentEventDecoder {

    public static final String TOPIC = "lms.enrollment.events";
    public static final String EVENT_TYPE = "EnrollmentCompleted";

    private final JsonMapper json = JsonMapper.builder().build();

    public Optional<EnrollmentCompleted> decode(ConsumerRecord<String, String> record) {
        if (record.value() == null) {
            throw new InvalidEventException("Null message");
        }
        JsonNode root;
        try {
            root = json.readTree(record.value());
        } catch (JacksonException e) {
            throw new InvalidEventException("Malformed event JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InvalidEventException("Event must be a JSON object");
        }
        if (!EVENT_TYPE.equals(root.path("eventType").asString(null))) {
            return Optional.empty();
        }
        JsonNode version = root.path("schemaVersion");
        if (!version.isIntegralNumber() || version.asInt() != 1) {
            throw new InvalidEventException("Unsupported schema version");
        }
        JsonNode payload = root.path("payload");
        if (!payload.isObject()) {
            throw new InvalidEventException("Event payload must be an object");
        }
        String learnerKey = text(payload, "learnerId");
        if (!learnerKey.equals(record.key())) {
            throw new InvalidEventException("Kafka key does not match learnerId");
        }
        return Optional.of(new EnrollmentCompleted(
                uuid(root, "eventId"),
                uuid(payload, "enrollmentId"),
                uuid(payload, "learnerId"),
                uuid(payload, "courseId"),
                instant(payload, "completedAt"),
                root.path("traceId").asString(null)));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isString() || value.asString().isBlank()) {
            throw new InvalidEventException("Missing or invalid " + field);
        }
        return value.asString();
    }

    private static UUID uuid(JsonNode node, String field) {
        try {
            return UUID.fromString(text(node, field));
        } catch (IllegalArgumentException e) {
            throw new InvalidEventException("Invalid " + field);
        }
    }

    private static Instant instant(JsonNode node, String field) {
        try {
            return Instant.parse(text(node, field));
        } catch (DateTimeParseException e) {
            throw new InvalidEventException("Invalid " + field);
        }
    }
}
