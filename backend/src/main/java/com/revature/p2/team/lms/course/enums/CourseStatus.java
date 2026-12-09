package com.revature.p2.team.lms.course.enums;

/**
 * Proposed lifecycle values; confirm with the shared API/database contract.
 * Lifecycle status is separate from Boolean isActive soft deletion.
 */
public enum CourseStatus {
    // Being prepared; this value alone does not implement publication access checks.
    DRAFT,
    // Intended publication state; services must also enforce team and active-state rules.
    PUBLISHED,
    // Lifecycle retirement is separate from the Boolean isActive soft-delete flag.
    ARCHIVED
}
