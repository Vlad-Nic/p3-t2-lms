package com.syskan.lms.notification.messaging;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ProcessedEventStore {

    private final JdbcTemplate jdbc;

    public ProcessedEventStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean claim(UUID eventId, String consumer) {
        String candidate = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO processed_events (id, event_id, consumer)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE id = id
                """, candidate, eventId.toString(), consumer);
        String owner = jdbc.queryForObject("""
                SELECT id FROM processed_events
                WHERE event_id = ? AND consumer = ?
                FOR UPDATE
                """, String.class, eventId.toString(), consumer);
        return candidate.equals(owner);
    }
}
