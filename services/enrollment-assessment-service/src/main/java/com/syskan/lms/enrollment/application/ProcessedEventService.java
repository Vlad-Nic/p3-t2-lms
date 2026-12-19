package com.syskan.lms.enrollment.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class ProcessedEventService {
    private final JdbcTemplate jdbc;

    public ProcessedEventService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Reserve the event ID inside the consumer's existing business transaction.
     * True: this transaction owns the event; perform the business operation.
     * False: another successful transaction already claimed it; skip the work.
     * If processing fails, let the exception roll back this reservation too.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean claim(UUID eventId, String eventType, String consumerName, UUID actorId) {
        return claimAs(eventId, eventType, consumerName,
                Objects.requireNonNull(actorId, "actorId is required").toString());
    }

    /** Infrastructure events may not carry a user ID; ADR 0001 permits system audit attribution. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean claimSystem(UUID eventId, String eventType, String consumerName) {
        return claimAs(eventId, eventType, consumerName, "system");
    }

    private boolean claimAs(UUID eventId, String eventType, String consumerName, String actor) {
        String candidateId = UUID.randomUUID().toString();
        String event = Objects.requireNonNull(eventId, "eventId is required").toString();
        String type = Objects.requireNonNull(eventType, "eventType is required");
        String consumer = Objects.requireNonNull(consumerName, "consumerName is required");

        // The unique key serializes competing consumers. Do not rely on the update
        // count: MySQL connector affected/found-row settings can change that result.
        jdbc.update("""
                INSERT INTO processed_events (
                    id, event_id, event_type, consumer_name, processed_at,
                    created_at, updated_at, created_by, version
                )
                VALUES (?, ?, ?, ?, UTC_TIMESTAMP(6),
                        UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), ?, 0)
                ON DUPLICATE KEY UPDATE id = id
                """, candidateId, event, type, consumer, actor);

        // Locking read observes the winning row even under REPEATABLE READ.
        String owner = jdbc.queryForObject("""
                SELECT id FROM processed_events
                WHERE consumer_name = ? AND event_id = ?
                FOR UPDATE
                """, String.class, consumer, event);
        return candidateId.equals(owner);
    }
}
