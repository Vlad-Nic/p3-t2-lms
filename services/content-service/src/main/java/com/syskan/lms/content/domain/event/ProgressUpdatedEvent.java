package com.syskan.lms.content.domain.event;

import java.time.Instant;
import java.util.UUID;

public class ProgressUpdatedEvent {

    private UUID learnerId;
    private UUID lessonId;
    private UUID courseId;
    private Integer progressPercent;
    private String status;
    private Instant occurredAt;

    public ProgressUpdatedEvent() {
    }

    public ProgressUpdatedEvent(UUID learnerId, UUID lessonId, UUID courseId, Integer progressPercent, String status, Instant occurredAt) {
        this.learnerId = learnerId;
        this.lessonId = lessonId;
        this.courseId = courseId;
        this.progressPercent = progressPercent;
        this.status = status;
        this.occurredAt = occurredAt;
    }

    public UUID getLearnerId() {
        return learnerId;
    }

    public void setLearnerId(UUID learnerId) {
        this.learnerId = learnerId;
    }

    public UUID getLessonId() {
        return lessonId;
    }

    public void setLessonId(UUID lessonId) {
        this.lessonId = lessonId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public void setCourseId(UUID courseId) {
        this.courseId = courseId;
    }

    public Integer getProgressPercent() {
        return progressPercent;
    }

    public void setProgressPercent(Integer progressPercent) {
        this.progressPercent = progressPercent;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}