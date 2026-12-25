package com.syskan.lms.course.domain;

// A published course must be archived before it can be deleted. The API answers 409.
public class CoursePublishedException extends CourseException {

    public CoursePublishedException() {
        super("COURSE_PUBLISHED", "Archive this course before deleting it");
    }
}
