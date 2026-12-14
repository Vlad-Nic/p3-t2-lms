package com.revature.p3.lms.contentservice.api.dto;

import java.time.Instant;
import java.util.UUID;
import com.revature.p3.lms.contentservice.domain.ProgressStatus;

public class ProgressResponse {

    private UUID id;
    private UUID learnerId;
    private UUID lessonId;
    private ProgressStatus status;
    private Integer progressPercent;
    private Instant startedAt;
    private Instant completedAt;

    public ProgressResponse(UUID id, UUID learnerId, UUID lessonId, ProgressStatus status,
                            Integer progressPercent, Instant startedAt, Instant completedAt) {
        this.id = id;
        this.learnerId = learnerId;
        this.lessonId = lessonId;
        this.status = status;
        this.progressPercent = progressPercent;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    public UUID getId() { return id; }
    public UUID getLearnerId() { return learnerId; }
    public UUID getLessonId() { return lessonId; }
    public ProgressStatus getStatus() { return status; }
    public Integer getProgressPercent() { return progressPercent; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
}
