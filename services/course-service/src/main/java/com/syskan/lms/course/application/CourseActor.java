package com.syskan.lms.course.application;

import java.util.UUID;

// Only a trainer or admin can be a writer. Never bind this record from a JSON body.
public record CourseActor(UUID id, boolean admin) {
    void requireOwner(UUID trainerId) {
        if (!admin && !id.equals(trainerId)) {
            throw new CourseAccessException("NOT_COURSE_OWNER", "Only the assigned trainer or an admin can change this course");
        }
    }

    UUID trainerForDraft(UUID requested) {
        if (requested != null) {
            requireOwner(requested);
            return requested;
        }
        return admin ? null : id;
    }
}
