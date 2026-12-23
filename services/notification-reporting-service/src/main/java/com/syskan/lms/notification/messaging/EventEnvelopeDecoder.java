package com.syskan.lms.notification.messaging;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EventEnvelopeDecoder {

    public static final String ENROLLMENT_EVENTS = "lms.enrollment.events";
    public static final String ASSESSMENT_EVENTS = "lms.assessment.events";
    public static final String COURSE_EVENTS = "lms.course.events";
    public static final String REVIEW_EVENTS = "lms.review.events";

    static final Map<String, String> KEY_FIELD_BY_TYPE = Map.of(
            "EnrollmentConfirmed", "learnerId",
            "EnrollmentRejected", "learnerId",
            "AssessmentGraded", "learnerId",
            "CoursePublished", "courseId",
            "CourseArchived", "courseId",
            "ReviewCreated", "courseId");

    private final JsonMapper json = JsonMapper.builder().build();

    public Optional<LmsEvent> decode(ConsumerRecord<String, String> record) {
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
        String type = root.path("eventType").asString(null);
        String keyField = type == null ? null : KEY_FIELD_BY_TYPE.get(type);
        if (keyField == null) {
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
        if (!text(payload, keyField).equals(record.key())) {
            throw new InvalidEventException("Kafka key does not match " + keyField);
        }
        return Optional.of(new LmsEvent(uuid(root, "eventId"), type, payload));
    }

    static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isString() || value.asString().isBlank()) {
            throw new InvalidEventException("Missing or invalid " + field);
        }
        return value.asString();
    }

    static UUID uuid(JsonNode node, String field) {
        try {
            return UUID.fromString(text(node, field));
        } catch (IllegalArgumentException e) {
            throw new InvalidEventException("Invalid " + field);
        }
    }
}
