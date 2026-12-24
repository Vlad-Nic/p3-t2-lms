package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Category;
import java.util.UUID;

public record CategoryResponse(UUID id, String name, String description) {

    static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription());
    }
}
