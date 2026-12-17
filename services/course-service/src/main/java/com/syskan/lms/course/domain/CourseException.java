package com.syskan.lms.course.domain;

// Parent of every course-service business error. Each error carries a short code
// (same codes as P2, e.g. COURSE_NOT_READY) that the REST step will send back to the client.
public abstract class CourseException extends RuntimeException {

    private final String code;

    protected CourseException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
