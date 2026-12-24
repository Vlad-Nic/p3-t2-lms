package com.syskan.lms.content.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syskan.lms.content.domain.CourseRef;
import com.syskan.lms.content.domain.CourseRefStatus;
import com.syskan.lms.content.domain.event.CourseEventEnvelope;
import com.syskan.lms.content.domain.event.CourseEventPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

@Component
public class CourseLifecycleListener {

    private static final Logger log = LoggerFactory.getLogger(CourseLifecycleListener.class);

    private final CourseRefRepository courseRefRepository;
    private final ObjectMapper objectMapper;

    public CourseLifecycleListener(CourseRefRepository courseRefRepository, ObjectMapper objectMapper) {
        this.courseRefRepository = courseRefRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.course-events}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    @Transactional
    public void onCourseEvent(String rawMessage) {
        CourseEventEnvelope envelope = parse(rawMessage);

        if (envelope == null || envelope.getPayload() == null) {
            log.warn("Ignoring malformed course event: {}", rawMessage);
            return;
        }

        String eventType = envelope.getEventType();
        CourseEventPayload payload = envelope.getPayload();

        if (payload.getCourseId() == null || payload.getTrainerId() == null) {
            log.warn("Ignoring course event with missing identifiers. eventType={}, payload={}", eventType, payload);
            return;
        }

        switch (eventType) {
            case "CoursePublished" -> upsertCourseRef(
                    payload.getCourseId(),
                    payload.getTrainerId(),
                    CourseRefStatus.PUBLISHED
            );
            case "CourseArchived" -> upsertCourseRef(
                    payload.getCourseId(),
                    payload.getTrainerId(),
                    CourseRefStatus.ARCHIVED
            );
            default -> log.debug("Ignoring unsupported course event type: {}", eventType);
        }
    }

    private CourseEventEnvelope parse(String rawMessage) {
        try {
            return objectMapper.readValue(rawMessage, CourseEventEnvelope.class);
        } catch (IOException e) {
            log.warn("Failed to parse course event JSON: {}", rawMessage, e);
            return null;
        }
    }

    private void upsertCourseRef(UUID courseId, UUID trainerId, CourseRefStatus status) {
        CourseRef courseRef = courseRefRepository.findById(courseId)
                .orElseGet(() -> new CourseRef(
                        courseId,
                        status,
                        Instant.now(),
                        trainerId.toString()
                ));

        courseRef.setStatus(status);
        courseRef.setSyncedAt(Instant.now());

        if (courseRef.getCreatedBy() == null) {
            courseRef.setCreatedBy(trainerId.toString());
        }

        courseRefRepository.save(courseRef);
    }
}