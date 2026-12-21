package com.syskan.lms.notification.messaging;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class CourseDirectory {

    public record Course(UUID courseId, UUID trainerId, String title) {
    }

    private final JdbcTemplate jdbc;

    public CourseDirectory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveCourse(UUID courseId, UUID trainerId, String title) {
        jdbc.update("""
                INSERT INTO course_projection (id, course_id, trainer_id, title)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE trainer_id = VALUES(trainer_id), title = VALUES(title), version = version + 1
                """, UUID.randomUUID().toString(), courseId.toString(), trainerId.toString(), title);
    }

    public Optional<Course> findCourse(UUID courseId) {
        return jdbc.query("SELECT trainer_id, title FROM course_projection WHERE course_id = ?",
                (rs, row) -> new Course(courseId, UUID.fromString(rs.getString("trainer_id")), rs.getString("title")),
                courseId.toString()).stream().findFirst();
    }

    public void addEnrollment(UUID enrollmentId, UUID courseId, UUID learnerId) {
        jdbc.update("""
                INSERT INTO course_enrollment (id, enrollment_id, course_id, learner_id)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE id = id
                """, UUID.randomUUID().toString(), enrollmentId.toString(), courseId.toString(), learnerId.toString());
    }

    public List<UUID> learnersOf(UUID courseId) {
        return jdbc.queryForList("SELECT DISTINCT learner_id FROM course_enrollment WHERE course_id = ?",
                String.class, courseId.toString()).stream().map(UUID::fromString).toList();
    }
}
