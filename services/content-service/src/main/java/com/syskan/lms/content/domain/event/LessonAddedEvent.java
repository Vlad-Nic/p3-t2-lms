package com.syskan.lms.content.domain.event;

import java.time.Instant;
import java.util.UUID;

public class LessonAddedEvent {

    private UUID lessonId;
    private UUID moduleId;
    private String title;
    private Integer position;
    private boolean required;
    private UUID createdBy;
    private Instant occurredAt;

    public LessonAddedEvent() {
    }

    public LessonAddedEvent(UUID lessonId, UUID moduleId, String title, Integer position, boolean required, UUID createdBy, Instant occurredAt) {
        this.lessonId = lessonId;
        this.moduleId = moduleId;
        this.title = title;
        this.position = position;
        this.required = required;
        this.createdBy = createdBy;
        this.occurredAt = occurredAt;
    }

    public UUID getLessonId() {
        return lessonId;
    }

    public void setLessonId(UUID lessonId) {
        this.lessonId = lessonId;
    }

    public UUID getModuleId() {
        return moduleId;
    }

    public void setModuleId(UUID moduleId) {
        this.moduleId = moduleId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public boolean isRequired() {
        return required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}