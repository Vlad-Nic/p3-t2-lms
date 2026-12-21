package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.domain.CourseStatus;
import com.syskan.lms.course.domain.ProcessedEvent;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.infrastructure.ProcessedEventRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Handles ValidateCourse saga commands (P3-SAG-002) per M4's MSG-001 contract.
// Runs idempotently inside one transaction: records processed_events and writes the outbox reply together.
@Service
public class ValidateCourseHandler {
    static final String CONSUMER_NAME = "course-validate-saga";

    private final CourseRepository courses;
    private final ProcessedEventRepository processedEvents;
    private final CourseEventOutbox outbox;
    private final Clock clock;
    private final JsonMapper json = JsonMapper.builder().build();

    public ValidateCourseHandler(CourseRepository courses, ProcessedEventRepository processedEvents,
                                 CourseEventOutbox outbox, Clock clock) {
        this.courses = courses;
        this.processedEvents = processedEvents;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public void handle(String rawMessage, String recordKey) {
        JsonNode root = parseObject(rawMessage);
        if (root.path("schemaVersion").asInt(-1) != 1 || !"ValidateCourse".equals(text(root, "eventType"))) {
            throw new InvalidSagaMessageException("Unsupported schemaVersion or eventType");
        }
        UUID eventId = uuid(root, "eventId");
        String traceId = text(root, "traceId");
        JsonNode payload = root.path("payload");
        if (!payload.isObject()) {
            throw new InvalidSagaMessageException("Missing payload object");
        }
        UUID sagaId = uuid(payload, "sagaId");
        UUID enrollmentId = uuid(payload, "enrollmentId");
        UUID courseId = uuid(payload, "courseId");
        uuid(payload, "learnerId");

        if (!enrollmentId.toString().equals(recordKey)) {
            throw new InvalidSagaMessageException("Kafka key must match enrollmentId");
        }
        if (processedEvents.existsByConsumerNameAndEventId(CONSUMER_NAME, eventId)) {
            return;
        }

        processedEvents.save(new ProcessedEvent(
                eventId, "ValidateCourse", CONSUMER_NAME, LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)));

        Optional<Course> found = courses.findById(courseId);
        if (found.isEmpty()) {
            outbox.recordSagaReply("CourseRejected", sagaId, enrollmentId, courseId, "COURSE_NOT_FOUND", traceId);
        } else if (found.get().getStatus() != CourseStatus.PUBLISHED) {
            outbox.recordSagaReply("CourseRejected", sagaId, enrollmentId, courseId, "COURSE_NOT_PUBLISHED", traceId);
        } else {
            outbox.recordSagaReply("CourseValidated", sagaId, enrollmentId, courseId, null, traceId);
        }
    }

    private JsonNode parseObject(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidSagaMessageException("Empty message");
        }
        try {
            JsonNode node = json.readTree(raw);
            if (!node.isObject()) {
                throw new InvalidSagaMessageException("Message must be a JSON object");
            }
            return node;
        } catch (JacksonException ex) {
            throw new InvalidSagaMessageException("Malformed JSON");
        }
    }

    private static String text(JsonNode object, String field) {
        JsonNode value = object.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new InvalidSagaMessageException("Missing " + field);
        }
        return value.asText();
    }

    private static UUID uuid(JsonNode object, String field) {
        String raw = text(object, field);
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new InvalidSagaMessageException("Invalid UUID " + field);
        }
    }
}
