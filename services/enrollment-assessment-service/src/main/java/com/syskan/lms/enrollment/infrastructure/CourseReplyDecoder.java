package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.CourseValidationReply;
import com.syskan.lms.enrollment.application.MessagingEventType;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.UUID;

@Component
public class CourseReplyDecoder {
    public static final String TOPIC = "lms.saga.enrollment.replies";
    private final JsonMapper json = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    public CourseValidationReply decode(ConsumerRecord<String, String> record) {
        if (!TOPIC.equals(record.topic()) || record.value() == null) {
            throw new InvalidMessagingEventException("Invalid reply topic or null message");
        }

        JsonNode root;
        try {
            root = json.readTree(record.value());
        } catch (JacksonException ex) {
            // Do not propagate the original JSON/parser diagnostic to DLT headers.
            throw new InvalidMessagingEventException("Malformed event JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InvalidMessagingEventException("Event must be a JSON object");
        }
        JsonNode version = root.path("schemaVersion");
        if (!version.isIntegralNumber() || !"1".equals(version.asText())) {
            throw new InvalidMessagingEventException("Unsupported schema version");
        }

        MessagingEventType type = switch (text(root, "eventType")) {
            case "CourseValidated" -> MessagingEventType.COURSE_VALIDATED;
            case "CourseRejected" -> MessagingEventType.COURSE_REJECTED;
            default -> throw new InvalidMessagingEventException("Unsupported course reply type");
        };
        UUID eventId = uuid(text(root, "eventId"), "eventId");
        Instant occurredAt;
        try {
            occurredAt = Instant.parse(text(root, "occurredAt"));
        } catch (DateTimeParseException ex) {
            throw new InvalidMessagingEventException("Invalid occurredAt timestamp");
        }
        String traceId = text(root, "traceId");
        JsonNode payload = root.path("payload");
        if (!payload.isObject()) {
            throw new InvalidMessagingEventException("Event payload must be an object");
        }
        UUID sagaId = uuid(text(payload, "sagaId"), "sagaId");
        String enrollmentKey = text(payload, "enrollmentId");
        UUID enrollmentId = uuid(enrollmentKey, "enrollmentId");
        UUID courseId = uuid(text(payload, "courseId"), "courseId");
        // Kafka partition keys are exact strings, not merely equivalent UUIDs.
        if (!enrollmentKey.equals(record.key())) {
            throw new InvalidMessagingEventException("Kafka key does not match enrollmentId");
        }
        String reason = type == MessagingEventType.COURSE_REJECTED ? text(payload, "reason") : null;
        return new CourseValidationReply(eventId, type, occurredAt, traceId,
                sagaId, enrollmentId, courseId, reason);
    }

    private static String text(JsonNode object, String field) {
        JsonNode value = object.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new InvalidMessagingEventException("Missing or invalid " + field);
        }
        return value.asText();
    }

    private static UUID uuid(String raw, String field) {
        try {
            UUID id = UUID.fromString(raw);
            if (id.toString().equals(raw)) {
                return id;
            }
        } catch (IllegalArgumentException ex) {
            // Normalize malformed and noncanonical identifiers into a permanent wire error.
        }
        throw new InvalidMessagingEventException("Invalid UUID: " + field);
    }
}
