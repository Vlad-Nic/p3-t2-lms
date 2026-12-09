package com.revature.p2.team.lms.content.dto;

import com.revature.p2.team.lms.content.domain.ProgressStatus;
import java.time.Instant;

public class ProgressResponse {

    private Long id;
    private Long learnerId;
    private Long lessonId;
    private ProgressStatus status;
    private Integer progressPercent;
    private Instant startedAt;
    private Instant completedAt;

    public ProgressResponse(
        Long id,
        Long learnerId,
        Long lessonId,
        ProgressStatus status,
        Integer progressPercent,
        Instant startedAt,
        Instant completedAt
    ) {
        this.id = id;
        this.learnerId = learnerId;
        this.lessonId = lessonId;
        this.status = status;
        this.progressPercent = progressPercent;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getLearnerId() {
        return learnerId;
    }

    public Long getLessonId() {
        return lessonId;
    }

    public ProgressStatus getStatus() {
        return status;
    }

    public Integer getProgressPercent() {
        return progressPercent;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
