package com.revature.p2.team.lms.content.dto;

import com.revature.p2.team.lms.content.domain.ResourceType;

public class ResourceResponse {

    private Long id;
    private String title;
    private String description;
    private ResourceType resourceType;
    private String resourceUrl;
    private String fileName;
    private String mimeType;
    private Integer displayOrder;

    public ResourceResponse(
        Long id,
        String title,
        String description,
        ResourceType resourceType,
        String resourceUrl,
        String fileName,
        String mimeType,
        Integer displayOrder
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.resourceType = resourceType;
        this.resourceUrl = resourceUrl;
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.displayOrder = displayOrder;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public String getResourceUrl() {
        return resourceUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public String getMimeType() {
        return mimeType;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }
}
