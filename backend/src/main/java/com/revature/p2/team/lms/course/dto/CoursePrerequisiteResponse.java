package com.revature.p2.team.lms.course.dto;

// id is the required COURSE ID, not the prerequisite relationship row's ID.
// Use only permitted target-course metadata; do not recursively embed courses.
public record CoursePrerequisiteResponse(Long id, String title) {
}

