package com.revature.p2.team.lms.course.model;

import com.revature.p2.team.lms.course.enums.CourseStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// One row of the courses table (V10).
// Objectives and prerequisites are separate tables with their own entities.
// Lessons and modules belong to Module 3 and are not mapped here.
@Entity
@Table(name = "courses")
public class Course extends AuditedEntity {

    @Column(nullable = false, length = 200)
    private String title;

    // The column is TEXT in V10. columnDefinition keeps Hibernate's
    // schema validation from expecting VARCHAR(255).
    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    // Many courses can share one category. LAZY loads it only when used.
    // Null is allowed while the course is a DRAFT.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    // Users belong to Module 1, so only the id is stored. The database FK
    // proves the user exists; the service must check the TRAINER role.
    @Column(name = "trainer_id")
    private Long trainerId;

    // Saved as the text DRAFT / PUBLISHED / ARCHIVED (VARCHAR(20)).
    // JdbcTypeCode stops Hibernate from expecting a MySQL ENUM column.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private CourseStatus status = CourseStatus.DRAFT;

    protected Course() {
    }

    // New courses always start as DRAFT.
    public Course(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }

    public CourseStatus getStatus() {
        return status;
    }

    // Publish/archive rules (category, trainer, objectives) are checked in the service.
    public void setStatus(CourseStatus status) {
        this.status = status;
    }
}