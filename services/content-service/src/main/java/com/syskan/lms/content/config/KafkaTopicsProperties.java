package com.syskan.lms.content.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.kafka.topics")
public class KafkaTopicsProperties {

    private String moduleCreated;
    private String lessonAdded;
    private String progressUpdated;
    private String lessonCompleted;
    private String courseCompleted;
    private String courseEvents;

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

    public String getCourseEvents() {
        return courseEvents;
    }

    public void setCourseEvents(String courseEvents) {
        this.courseEvents = courseEvents;
    }
}