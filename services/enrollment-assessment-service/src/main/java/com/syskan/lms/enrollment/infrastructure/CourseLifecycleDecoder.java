package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.CourseLifecycleNotice;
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
public class CourseLifecycleDecoder {
    public static final String TOPIC = "lms.course.events";
    private final JsonMapper json = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    public CourseLifecycleNotice decode(ConsumerRecord<String, String> record) {
        if (!TOPIC.equals(record.topic()) || record.value() == null) {
            throw new InvalidMessagingEventException("Invalid course event topic or null message");
        }
        JsonNode root;
        try {
            root = json.readTree(record.value());
        } catch (JacksonException ex) {
            throw new InvalidMessagingEventException("Malformed course event JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InvalidMessagingEventException("Course event must be an object");
        }
        JsonNode version = root.path("schemaVersion");
        if (!version.isIntegralNumber() || !"1".equals(version.asText())) {
            throw new InvalidMessagingEventException("Unsupported course event schema version");
        }
        String type = text(root, "eventType");
        if (!"CourseArchived".equals(type) && !"CoursePublished".equals(type)) {
            throw new InvalidMessagingEventException("Unsupported course event type");
        }
        UUID eventId = uuid(text(root, "eventId"));
        UUID courseId = uuid(text(root.path("payload"), "courseId"));
        if (!courseId.toString().equals(record.key())) {
            throw new InvalidMessagingEventException("Kafka key does not match courseId");
        }
        Instant time;
        try {
            time = Instant.parse(text(root, "occurredAt"));
        } catch (DateTimeParseException ex) {
            throw new InvalidMessagingEventException("Invalid course event timestamp");
        }
        if (time.isBefore(Instant.EPOCH) || time.isAfter(Instant.parse("9999-12-31T23:59:59.999999Z"))) {
            throw new InvalidMessagingEventException("Course event timestamp out of range");
        }
        return new CourseLifecycleNotice(eventId, type, courseId, time, text(root, "traceId"));
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.path(field);
        if (!node.isTextual() || node.asText().isBlank()) {
            throw new InvalidMessagingEventException("Missing or invalid " + field);
        }
        return node.asText();
    }

    private static UUID uuid(String raw) {
        try {
            UUID id = UUID.fromString(raw);
            if (id.toString().equals(raw)) return id;
        } catch (IllegalArgumentException ex) {
            // Invalid identifier is a permanent wire error.
        }
        throw new InvalidMessagingEventException("Invalid course event UUID");
    }
}
