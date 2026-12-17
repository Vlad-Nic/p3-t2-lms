package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.CourseException;
import java.util.UUID;

// No course with this id in course_db. The API will answer 404.
public class CourseNotFoundException extends CourseException {

    public CourseNotFoundException(UUID courseId) {
        super("COURSE_NOT_FOUND", "Course " + courseId + " was not found");
    }
}
