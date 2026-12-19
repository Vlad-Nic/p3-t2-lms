package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.CourseException;
import java.util.UUID;

// No category with this id in course_db. The API will answer 404.
public class CategoryNotFoundException extends CourseException {

    public CategoryNotFoundException(UUID categoryId) {
        super("CATEGORY_NOT_FOUND", "Category " + categoryId + " was not found");
    }
}
