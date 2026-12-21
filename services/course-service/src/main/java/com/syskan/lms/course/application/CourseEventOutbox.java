package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.domain.OutboxEvent;
import com.syskan.lms.course.infrastructure.OutboxEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

// Writes MSG-001 schemaVersion=1 event envelopes into the outbox table inside the caller's transaction.
@Component
public class CourseEventOutbox {
    private final OutboxEventRepository outbox;
    private final Clock clock;
    private final String courseEventsTopic;
    private final String enrollmentRepliesTopic;
    private final JsonMapper json = JsonMapper.builder().build();

    public CourseEventOutbox(
            OutboxEventRepository outbox,
            Clock clock,
            @Value("${lms.messaging.topics.course-events:lms.course.events}") String courseEventsTopic,
            @Value("${lms.messaging.topics.enrollment-replies:lms.saga.enrollment.replies}") String enrollmentRepliesTopic) {
        this.outbox = outbox;
        this.clock = clock;
        this.courseEventsTopic = courseEventsTopic;
        this.enrollmentRepliesTopic = enrollmentRepliesTopic;
    }

    public OutboxEvent recordCoursePublished(Course course) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("courseId", course.getId().toString());
        payload.put("title", course.getTitle());
        payload.put("trainerId", course.getTrainerId().toString());
        payload.put("categoryId", course.getCategory().getId().toString());
        payload.put("publishedAt", course.getPublishedAt().toInstant(ZoneOffset.UTC).toString());
        return save("Course", course.getId(), "CoursePublished", courseEventsTopic, course.getId(), payload, traceId());
    }

    public OutboxEvent recordCourseArchived(Course course) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("courseId", course.getId().toString());
        payload.put("title", course.getTitle());
        payload.put("trainerId", course.getTrainerId().toString());
        return save("Course", course.getId(), "CourseArchived", courseEventsTopic, course.getId(), payload, traceId());
    }

    public OutboxEvent recordSagaReply(String eventType, UUID sagaId, UUID enrollmentId,
                                       UUID courseId, String reason, String traceId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sagaId", sagaId.toString());
        payload.put("enrollmentId", enrollmentId.toString());
        payload.put("courseId", courseId.toString());
        if (reason != null) {
            payload.put("reason", reason);
        }
        return save("EnrollmentSaga", enrollmentId, eventType, enrollmentRepliesTopic, enrollmentId, payload, traceId);
    }

    public OutboxEvent save(String aggregateType, UUID aggregateId, String eventType,
                            String topic, UUID messageKey, Map<String, Object> payload, String traceId) {
        UUID eventId = UUID.randomUUID();
        Instant now = clock.instant();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId.toString());
        envelope.put("eventType", eventType);
        envelope.put("schemaVersion", 1);
        envelope.put("occurredAt", now.toString());
        envelope.put("traceId", traceId);
        envelope.put("payload", payload);

        OutboxEvent row = new OutboxEvent(
                eventId, aggregateType, aggregateId, eventType, topic, messageKey,
                json.writeValueAsString(envelope), LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        return outbox.save(row);
    }

    private String traceId() {
        String current = MDC.get("traceId");
        return current == null ? UUID.randomUUID().toString() : current;
    }
}
