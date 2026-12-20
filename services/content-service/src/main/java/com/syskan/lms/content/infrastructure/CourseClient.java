package com.syskan.lms.content.infrastructure;

import java.util.UUID;

public interface CourseClient {

    CourseReference get(UUID courseId, String bearerToken);

    record CourseReference(UUID id, UUID trainerId) {
    }
}