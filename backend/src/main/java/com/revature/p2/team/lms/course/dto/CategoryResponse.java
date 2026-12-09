package com.revature.p2.team.lms.course.dto;

// Small category projection used by the picker and nested course responses.
// Audits, trusted team context and JPA entities are not exposed to the learner.
public record CategoryResponse(Long id, String name) {
}
