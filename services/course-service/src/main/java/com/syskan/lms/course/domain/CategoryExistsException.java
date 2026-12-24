package com.syskan.lms.course.domain;

// Another category already uses this name. The API answers 409.
public class CategoryExistsException extends CourseException {

    public CategoryExistsException(String name) {
        super("CATEGORY_EXISTS", "A category named '" + name + "' already exists");
    }
}
