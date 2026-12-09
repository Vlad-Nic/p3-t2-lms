package com.revature.p2.team.lms.content.dto;

import java.util.List;

public class LessonResponse {

    private Long id;
    private Long moduleId;
    private String title;
    private String description;
    private Integer position;
    private boolean required;

    private List<ResourceResponse> resources;

    public LessonResponse(Long id, Long moduleId, String title, String description, Integer position, boolean required, List<ResourceResponse> resources) {
        this.id = id;
        this.moduleId = moduleId;
        this.title = title;
        this.description = description;
        this.position = position;
        this.required = required;
        this.resources = resources;
    }

    public Long getId() {
        return id;
    }

    public Long getModuleId() {
        return moduleId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Integer getPosition() {
        return position;
    }

    public boolean isRequired() {
        return required;
    }

    public List<ResourceResponse> getResources() {
        return resources;
    }
}
