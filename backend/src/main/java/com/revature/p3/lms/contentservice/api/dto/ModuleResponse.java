package com.revature.p3.lms.contentservice.api.dto;

import java.util.List;
import java.util.UUID;

public class ModuleResponse {

    private UUID id;
    private UUID courseId;
    private String title;
    private String description;
    private Integer position;
    private List<LessonResponse> lessons;

    public ModuleResponse(UUID id, UUID courseId, String title, String description,
                          Integer position, List<LessonResponse> lessons) {
        this.id = id;
        this.courseId = courseId;
        this.title = title;
        this.description = description;
        this.position = position;
        this.lessons = lessons;
    }

    public UUID getId() { return id; }
    public UUID getCourseId() { return courseId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Integer getPosition() { return position; }
    public List<LessonResponse> getLessons() { return lessons; }
}
