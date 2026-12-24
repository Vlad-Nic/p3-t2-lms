package com.syskan.lms.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

// One row of the courses table.
// Step 9: status and published_at have NO public setters. They only change through
// publish() and archive(), which always check CourseStatus.canMoveTo(), so no code can skip
// the lifecycle rule (review request).
@Entity
@Table(name = "courses")
// Deleted courses are left out of every query made through this entity.
@SQLRestriction("deleted_at IS NULL")
public class Course extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    // categories is in this same database, so this is a real link (foreign key).
    // LAZY = the category is only loaded if the code asks for it.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    // The trainer lives in identity-service. We keep only their UUID: no link, no foreign key.
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "trainer_id", length = 36)
    private UUID trainerId;

    // STRING = stored as 'DRAFT', not as a number. VARCHAR matches the V1 column type
    // (without it, Hibernate would expect a MySQL ENUM column and validation would fail).
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private CourseStatus status = CourseStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private CourseLevel level;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected Course() {
    }

    // Every new course starts as a DRAFT with a title and a description.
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

    public void edit(String title, String description, Category category, CourseLevel level) {
        if (status == CourseStatus.PUBLISHED && category == null) {
            throw new CourseNotReadyException("a category");
        }
        this.title = title;
        this.description = description;
        this.category = category;
        this.level = level;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public UUID getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(UUID trainerId) {
        this.trainerId = trainerId;
    }

    public CourseStatus getStatus() {
        return status;
    }

    // DRAFT -> PUBLISHED. "now" is passed in (from the service's Clock) so tests can choose the time.
    public void publish(LocalDateTime now) {
        requireMoveTo(CourseStatus.PUBLISHED);
        // Same readiness rule as P2: a course needs a category and a trainer before it goes live.
        // (P2 also needed an objective; objectives come in a later step.)
        List<String> missing = new ArrayList<>();
        if (category == null) {
            missing.add("a category");
        }
        if (trainerId == null) {
            missing.add("a trainer");
        }
        if (!missing.isEmpty()) {
            throw new CourseNotReadyException(String.join(" and ", missing));
        }
        status = CourseStatus.PUBLISHED;
        publishedAt = now;
    }

    // PUBLISHED -> ARCHIVED. published_at is kept, so we still know when it went live.
    public void archive() {
        requireMoveTo(CourseStatus.ARCHIVED);
        status = CourseStatus.ARCHIVED;
    }

    // Soft delete: only DRAFT and ARCHIVED courses. The category is released so it can be deleted.
    public void delete(LocalDateTime now) {
        if (status == CourseStatus.PUBLISHED) {
            throw new CoursePublishedException();
        }
        deletedAt = now;
        category = null;
    }

    private void requireMoveTo(CourseStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidStatusTransitionException(status, next);
        }
    }

    public CourseLevel getLevel() {
        return level;
    }

    public void setLevel(CourseLevel level) {
        this.level = level;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }
}
