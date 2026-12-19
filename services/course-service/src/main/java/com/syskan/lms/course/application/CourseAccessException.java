package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.CourseException;

public class CourseAccessException extends CourseException {
    public CourseAccessException(String code, String message) {
        super(code, message);
    }
}
