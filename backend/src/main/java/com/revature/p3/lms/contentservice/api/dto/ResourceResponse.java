package com.revature.p3.lms.contentservice.api.dto;

import com.revature.p3.lms.contentservice.domain.ResourceType;
import java.util.UUID;

public class ResourceResponse {

    private UUID id;
    private String title;
    private String description;
    private ResourceType resourceType;
    private String resourceUrl;
    private String fileName;
    private String mimeType;
    private Integer displayOrder;

    public ResourceResponse(
        UUID id,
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

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ResourceType getResourceType() { return resourceType; }
    public String getResourceUrl() { return resourceUrl; }
    public String getFileName() { return fileName; }
    public String getMimeType() { return mimeType; }
    public Integer getDisplayOrder() { return displayOrder; }
}
