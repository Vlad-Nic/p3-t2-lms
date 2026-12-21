package com.syskan.lms.enrollment.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Serializes requests, validation replies and archival for the same course. */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class CourseEnrollmentGate {
    private final JdbcTemplate jdbc;
    public CourseEnrollmentGate(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public boolean lockAndIsArchived(UUID courseId) {
        // Insert on first contact; an existing row is locked by the no-op update.
        // The following locking read observes the latest committed state.
        jdbc.update("""
                INSERT INTO course_enrollment_gate (id, created_by)
                VALUES (?, 'system') ON DUPLICATE KEY UPDATE id = id
                """, courseId.toString());
        Boolean archived = jdbc.queryForObject("""
                SELECT archived_at IS NOT NULL FROM course_enrollment_gate
                WHERE id = ? FOR UPDATE
                """, Boolean.class, courseId.toString());
        return Boolean.TRUE.equals(archived);
    }

    public void markArchived(UUID courseId, Instant occurredAt) {
        jdbc.update("""
                UPDATE course_enrollment_gate
                SET archived_at = ?, updated_at = UTC_TIMESTAMP(6), version = version + 1
                WHERE id = ?
                """, LocalDateTime.ofInstant(occurredAt.truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC), courseId.toString());
    }

    public List<UUID> pendingSagaIds(UUID courseId) {
        // No saga lock during candidate selection; callers acquire saga locks
        // in deterministic order and re-check terminal state after locking.
        return jdbc.query("""
                SELECT s.id FROM saga_state s JOIN enrollments e ON e.id = s.enrollment_id
                WHERE e.course_id = ? AND s.status = 'VALIDATING'
                ORDER BY s.id
                """, (rs, row) -> UUID.fromString(rs.getString(1)), courseId.toString());
    }
}
