package com.revature.p2.team.lms.course.dto;

// Populate through Identity's eventual service interface, not its repository.
// Do not return a password hash, JWT, email address or complete user entity.
public record TrainerSummaryResponse(Long id, String displayName) {
}

