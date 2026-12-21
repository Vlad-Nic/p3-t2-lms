package com.syskan.lms.enrollment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "assessments")
public class Assessment extends BaseEntity {
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "course_id", nullable = false, updatable = false, length = 36)
    private UUID courseId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private AssessmentStatus status = AssessmentStatus.DRAFT;

    @Column(name = "pass_mark", nullable = false)
    private int passMark = 70;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected Assessment() {}

    public Assessment(UUID courseId, String title, UUID creatorId) {
        super(creatorId);
        this.courseId = Objects.requireNonNull(courseId, "courseId is required");
        this.title = Objects.requireNonNull(title, "title is required");
    }

    /** The application service will enforce ownership and lifecycle rules before editing. */
    public void updateDetails(String title, String description, int passMark) {
        if (passMark < 0 || passMark > 100) {
            throw new IllegalArgumentException("Pass mark must be between 0 and 100");
        }
        this.title = Objects.requireNonNull(title, "title is required");
        this.description = description;
        this.passMark = passMark;
    }

    public void publish() { status = AssessmentStatus.PUBLISHED; }
    public void close() { status = AssessmentStatus.CLOSED; }
    public void deactivate() { active = false; }

    public UUID getCourseId() { return courseId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public AssessmentStatus getStatus() { return status; }
    public int getPassMark() { return passMark; }
    public boolean isActive() { return active; }
}
