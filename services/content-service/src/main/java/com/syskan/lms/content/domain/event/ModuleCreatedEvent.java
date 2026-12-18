package com.syskan.lms.content.domain.event;

import java.time.Instant;
import java.util.UUID;

public class ModuleCreatedEvent {

    private UUID moduleId;
    private UUID courseId;
    private String title;
    private Integer position;
    private UUID createdBy;
    private Instant occurredAt;

    public ModuleCreatedEvent() {
    }

    public ModuleCreatedEvent(UUID moduleId, UUID courseId, String title, Integer position, UUID createdBy, Instant occurredAt) {
        this.moduleId = moduleId;
        this.courseId = courseId;
        this.title = title;
        this.position = position;
        this.createdBy = createdBy;
        this.occurredAt = occurredAt;
    }

    public UUID getModuleId() {
        return moduleId;
    }

    public void setModuleId(UUID moduleId) {
        this.moduleId = moduleId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public void setCourseId(UUID courseId) {
        this.courseId = courseId;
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