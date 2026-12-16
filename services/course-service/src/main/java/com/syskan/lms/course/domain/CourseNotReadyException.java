package com.syskan.lms.course.domain;

// Thrown when a DRAFT is missing something it needs before publishing (P2 rule). The API will answer 409.
public class CourseNotReadyException extends CourseException {

    public CourseNotReadyException(String missing) {
        super("COURSE_NOT_READY", "Course cannot be published yet. It needs " + missing);
    }
}
