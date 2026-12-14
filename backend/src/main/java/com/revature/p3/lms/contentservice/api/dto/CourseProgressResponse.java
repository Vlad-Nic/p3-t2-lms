package com.revature.p3.lms.contentservice.api.dto;

import java.util.List;
import java.util.UUID;

public class CourseProgressResponse {

    private UUID learnerId;
    private UUID courseId;
    private Integer completionPercent;
    private boolean completed;
    private List<ProgressResponse> lessonProgress;

    public CourseProgressResponse(UUID learnerId, UUID courseId, Integer completionPercent,
                                  boolean completed, List<ProgressResponse> lessonProgress) {
        this.learnerId = learnerId;
        this.courseId = courseId;
        this.completionPercent = completionPercent;
        this.completed = completed;
        this.lessonProgress = lessonProgress;
    }

    public UUID getLearnerId() { return learnerId; }
    public UUID getCourseId() { return courseId; }
    public Integer getCompletionPercent() { return completionPercent; }
    public boolean isCompleted() { return completed; }
    public List<ProgressResponse> getLessonProgress() { return lessonProgress; }
}