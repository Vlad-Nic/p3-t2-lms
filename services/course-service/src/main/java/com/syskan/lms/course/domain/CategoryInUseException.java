package com.syskan.lms.course.domain;

// A category that a course still uses can't be deleted. The API answers 409.
public class CategoryInUseException extends CourseException {

    public CategoryInUseException() {
        super("CATEGORY_IN_USE", "This category is still used by a course");
    }
}
