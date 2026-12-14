package com.revature.p3.lms.contentservice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "learner_progress",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_learner_lesson",
            columnNames = {"learner_id", "lesson_id"}
        )
    }
)
public class LearnerProgress {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Reference to learner owned by M1.
    @Column(name = "learner_id", nullable = false)
    private UUID learnerId;

    // Lesson this progress record belongs to.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ProgressStatus status = ProgressStatus.NOT_STARTED;

    @Column(name = "progress_percent", nullable = false)
    private Integer progressPercent = 0;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    // Optimistic locking.
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // Audit information.
    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LearnerProgress() {
    }

    public LearnerProgress(
        UUID learnerId,
        Lesson lesson,
        String createdBy
    ) {
        this.learnerId = learnerId;
        this.lesson = lesson;
        this.createdBy = createdBy;
    }

    @PrePersist
    protected void onCreate() {

        if (this.id == null) {
            this.id = UUID.randomUUID();
        }

        if (this.createdBy == null || this.createdBy.isBlank()) {
            this.createdBy = "system";
        }

        Instant now = Instant.now();

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getLearnerId() {
        return learnerId;
    }

    public void setLearnerId(UUID learnerId) {
        this.learnerId = learnerId;
    }

    public Lesson getLesson() {
        return lesson;
    }

    public void setLesson(Lesson lesson) {
        this.lesson = lesson;
    }

    public ProgressStatus getStatus() {
        return status;
    }

    public void setStatus(ProgressStatus status) {
        this.status = status;
    }

    public Integer getProgressPercent() {
        return progressPercent;
    }

    public void setProgressPercent(Integer progressPercent) {
        this.progressPercent = progressPercent;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Long getVersion() {
        return version;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
