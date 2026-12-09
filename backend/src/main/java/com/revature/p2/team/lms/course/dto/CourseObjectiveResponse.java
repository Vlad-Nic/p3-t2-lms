package com.revature.p2.team.lms.course.dto;

// An objective has a stable ID; position controls display order, not identity.
// The service supplies active objectives already ordered by position.
public record CourseObjectiveResponse(Long id, Integer position, String text) {
}

