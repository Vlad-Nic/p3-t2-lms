package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class OutboxWriter {
    private final OutboxRepository outbox;
    private final JsonMapper json = JsonMapper.builder().build();

    public OutboxWriter(OutboxRepository outbox) {
        this.outbox = outbox;
    }

    /**
     * Must be called inside the business transaction, never independently.
     * The partition key is derived from the payload according to MSG-001.
     * Event-specific payload construction belongs to the calling workflow.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent append(UUID actorId, String aggregateType, UUID aggregateId,
                              MessagingEventType type, String traceId, Map<String, ?> payload) {
        // Optional null values are omitted from the wire envelope. Required
        // event-specific fields remain the responsibility of the calling workflow.
        Map<String, Object> data = new LinkedHashMap<>();
        Objects.requireNonNull(payload, "payload is required").forEach((key, value) -> {
            Objects.requireNonNull(key, "payload field name is required");
            if (value != null) {
                data.put(key, value);
            }
        });
        UUID messageKey = UUID.fromString(Objects.requireNonNull(
                data.get(type.keyField()), "Missing partition key: " + type.keyField()).toString());
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        EventEnvelope envelope = new EventEnvelope(eventId, type.eventType(), 1,
                now.toString(), Objects.requireNonNull(traceId, "traceId is required"), data);

        return outbox.save(new OutboxEvent(eventId, actorId, aggregateType, aggregateId,
                type.eventType(), type.topic(), messageKey, json.writeValueAsString(envelope), now));
    }
}
