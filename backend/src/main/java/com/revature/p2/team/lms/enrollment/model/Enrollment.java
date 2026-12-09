package com.revature.p2.team.lms.enrollment.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import com.revature.p2.team.lms.common.model.AuditableEntity;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "enrollment", uniqueConstraints = {
        @UniqueConstraint(name = "uk_enrollment_learner_course", columnNames = {
                "learner_id",
                "course_id"
        })
})
public class Enrollment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "learner_id", nullable = false)
    private Long learnerId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private EnrollmentStatus status = EnrollmentStatus.ACTIVE;

    @Column(name = "enrolled_at", nullable = false)
    private LocalDateTime enrolledAt;

    protected Enrollment() {
        // Required by JPA
    }

    public Enrollment(
            Long learnerId,
            Long courseId) {

        this.learnerId = learnerId;
        this.courseId = courseId;
        this.status = EnrollmentStatus.ACTIVE;
        this.enrolledAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getLearnerId() {
        return learnerId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    public LocalDateTime getEnrolledAt() {
        return enrolledAt;
    }

    public void setStatus(EnrollmentStatus status) {
        this.status = status;
    }

    public void cancel() {

        this.status = EnrollmentStatus.CANCELLED;
        setActive(false);
    }

    public void reactivate() {

        this.status = EnrollmentStatus.ACTIVE;
        setActive(true);
    }
}