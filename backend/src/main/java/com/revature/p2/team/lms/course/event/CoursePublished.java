package com.revature.p2.team.lms.course.event;

/** A course entered the published state with an assigned trainer. */
public record CoursePublished(Long courseId, Long trainerId, String courseTitle) {
}
