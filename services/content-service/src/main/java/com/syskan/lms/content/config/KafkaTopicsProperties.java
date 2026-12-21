package com.syskan.lms.content.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.kafka.topics")
public class KafkaTopicsProperties {

    private String moduleCreated;
    private String lessonAdded;
    private String progressUpdated;
    private String lessonCompleted;
    private String courseCompleted;
    private String coursePublished;
    private String courseArchived;

    public String getModuleCreated() {
        return moduleCreated;
    }

    public void setModuleCreated(String moduleCreated) {
        this.moduleCreated = moduleCreated;
    }

    public String getLessonAdded() {
        return lessonAdded;
    }

    public void setLessonAdded(String lessonAdded) {
        this.lessonAdded = lessonAdded;
    }

    public String getProgressUpdated() {
        return progressUpdated;
    }

    public void setProgressUpdated(String progressUpdated) {
        this.progressUpdated = progressUpdated;
    }

    public String getLessonCompleted() {
        return lessonCompleted;
    }

    public void setLessonCompleted(String lessonCompleted) {
        this.lessonCompleted = lessonCompleted;
    }

    public String getCourseCompleted() {
        return courseCompleted;
    }

    public void setCourseCompleted(String courseCompleted) {
        this.courseCompleted = courseCompleted;
    }

    public String getCoursePublished() {
        return coursePublished;
    }

    public void setCoursePublished(String coursePublished) {
        this.coursePublished = coursePublished;
    }

    public String getCourseArchived() {
        return courseArchived;
    }

    public void setCourseArchived(String courseArchived) {
        this.courseArchived = courseArchived;
    }
}