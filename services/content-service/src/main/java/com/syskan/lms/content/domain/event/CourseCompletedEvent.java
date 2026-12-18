package com.syskan.lms.content.domain.event;

import java.time.Instant;
import java.util.UUID;

public class CourseCompletedEvent {

    private UUID learnerId;
    private UUID courseId;
    private Instant occurredAt;

    public CourseCompletedEvent() {
    }

    public CourseCompletedEvent(UUID learnerId, UUID courseId, Instant occurredAt) {
        this.learnerId = learnerId;
        this.courseId = courseId;
        this.occurredAt = occurredAt;
    }

    public UUID getLearnerId() {
        return learnerId;
    }

    public void setLearnerId(UUID learnerId) {
        this.learnerId = learnerId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public void setCourseId(UUID courseId) {
        this.courseId = courseId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}