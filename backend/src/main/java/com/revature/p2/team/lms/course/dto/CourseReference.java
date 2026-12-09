package com.revature.p2.team.lms.course.dto;

import com.revature.p2.team.lms.course.enums.CourseStatus;

/** Small course projection for selectors; not the full catalogue response. */
public record CourseReference(Long id, String title, String description, CourseStatus status) {}
