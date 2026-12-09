package com.revature.p2.team.lms.content.dto;

import java.util.List;

public class CourseProgressResponse {

    private Long learnerId;
    private Long courseId;
    private Integer completionPercent;
    private boolean completed;
    private List<ProgressResponse> lessonProgress;

    public CourseProgressResponse(
        Long learnerId,
        Long courseId,
        Integer completionPercent,
        boolean completed,
        List<ProgressResponse> lessonProgress
    ) {
        this.learnerId = learnerId;
        this.courseId = courseId;
        this.completionPercent = completionPercent;
        this.completed = completed;
        this.lessonProgress = lessonProgress;
    }

    public Long getLearnerId() {
        return learnerId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public Integer getCompletionPercent() {
        return completionPercent;
    }

    public boolean isCompleted() {
        return completed;
    }

    public List<ProgressResponse> getLessonProgress() {
        return lessonProgress;
    }
}