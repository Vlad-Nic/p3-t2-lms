package com.syskan.lms.course.domain;

// The three lifecycle states of a course (design §4.2: DRAFT, PUBLISHED, ARCHIVED).
// The rule for moving between them lives here, in the domain, not in a controller.
public enum CourseStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED;

    // Returns true only for the two allowed moves:
    // DRAFT -> PUBLISHED and PUBLISHED -> ARCHIVED.
    // Any other move is invalid; later the API will answer it with 409 Conflict.
    public boolean canMoveTo(CourseStatus next) {
        return switch (this) {
            case DRAFT -> next == PUBLISHED;
            case PUBLISHED -> next == ARCHIVED;
            case ARCHIVED -> false;
        };
    }
}
