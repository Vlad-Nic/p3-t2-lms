package com.revature.p3.lms.contentservice.api.dto;

import java.util.List;
import java.util.UUID;

public class LessonResponse {

    private UUID id;
    private UUID moduleId;
    private String title;
    private String description;
    private Integer position;
    private boolean required;
    private List<ResourceResponse> resources;

    public LessonResponse(UUID id, UUID moduleId, String title, String description,
                          Integer position, boolean required, List<ResourceResponse> resources) {
        this.id = id;
        this.moduleId = moduleId;
        this.title = title;
        this.description = description;
        this.position = position;
        this.required = required;
        this.resources = resources;
    }

    public UUID getId() { return id; }
    public UUID getModuleId() { return moduleId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Integer getPosition() { return position; }
    public boolean isRequired() { return required; }
    public List<ResourceResponse> getResources() { return resources; }
}
