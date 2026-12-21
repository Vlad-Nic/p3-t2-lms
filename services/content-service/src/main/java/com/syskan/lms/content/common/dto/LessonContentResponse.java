package com.syskan.lms.content.common.dto;

import java.util.UUID;

public class LessonContentResponse {

    private UUID lessonId;
    private String title;
    private String description;
    private String bodyText;

    public LessonContentResponse(
        UUID lessonId,
        String title,
        String description,
        String bodyText
    ) {
        this.lessonId = lessonId;
        this.title = title;
        this.description = description;
        this.bodyText = bodyText;
    }

    public UUID getLessonId() {
        return lessonId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getBodyText() {
        return bodyText;
    }
}