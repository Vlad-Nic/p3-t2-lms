package com.syskan.lms.content.domain.event;

import java.time.Instant;
import java.util.UUID;

public class CoursePublishedEvent {

    private UUID courseId;
    private UUID trainerId;
    private Instant occurredAt;

    public CoursePublishedEvent() {
    }

    public CoursePublishedEvent(UUID courseId, UUID trainerId, Instant occurredAt) {
        this.courseId = courseId;
        this.trainerId = trainerId;
        this.occurredAt = occurredAt;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public void setCourseId(UUID courseId) {
        this.courseId = courseId;
    }

    public UUID getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(UUID trainerId) {
        this.trainerId = trainerId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}