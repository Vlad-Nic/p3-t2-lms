package com.revature.p2.team.lms.content.dto;

import java.util.List;

public class ModuleResponse {

    private Long id;
    private Long courseId;
    private String title;
    private String description;
    private Integer position;

    private List<LessonResponse> lessons;

    public ModuleResponse(
        Long id,
        Long courseId,
        String title,
        String description,
        Integer position,
        List<LessonResponse> lessons
    ) {
        this.id = id;
        this.courseId = courseId;
        this.title = title;
        this.description = description;
        this.position = position;
        this.lessons = lessons;
    }

    public Long getId() {
        return id;
    }

    public Long getCourseId() {
        return courseId;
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

    public List<LessonResponse> getLessons() {
        return lessons;
    }
}
