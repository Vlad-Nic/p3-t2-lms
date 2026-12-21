package com.syskan.lms.review.messaging;

import com.syskan.lms.review.common.RequestIdFilter;
import com.syskan.lms.review.domain.OutboxEvent;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ReviewEventOutbox {

    public static final String TOPIC = "lms.review.events";
    public static final String REVIEW_CREATED = "ReviewCreated";

    private final OutboxRepository outbox;
    private final JsonMapper json = JsonMapper.builder().build();

    public ReviewEventOutbox(OutboxRepository outbox) {
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent recordReviewCreated(Review review) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reviewId", review.getId().toString());
        payload.put("courseId", review.getCourseId().toString());
        payload.put("enrollmentId", review.getEnrollmentId().toString());
        payload.put("learnerId", review.getLearnerId().toString());
        payload.put("rating", review.getRating());
        payload.put("createdAt", review.getCreatedAt().toString());

        UUID eventId = UUID.randomUUID();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId.toString());
        envelope.put("eventType", REVIEW_CREATED);
        envelope.put("schemaVersion", 1);
        envelope.put("occurredAt", Instant.now().truncatedTo(ChronoUnit.MICROS).toString());
        envelope.put("traceId", traceId());
        envelope.put("payload", payload);

        return outbox.save(new OutboxEvent(eventId, "Review", review.getId(), REVIEW_CREATED, TOPIC,
                review.getCourseId(), json.writeValueAsString(envelope)));
    }

    static String traceId() {
        String traceId = MDC.get("traceId");
        return traceId != null ? traceId : MDC.get(RequestIdFilter.MDC_KEY);
    }
}
