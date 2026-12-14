package com.revature.p3.lms.contentservice.api.dto;

import jakarta.validation.constraints.NotBlank;

public class UpdateModuleRequest {

    @NotBlank(message = "Module title is required")
    private String title;

    private String description;

    public UpdateModuleRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}