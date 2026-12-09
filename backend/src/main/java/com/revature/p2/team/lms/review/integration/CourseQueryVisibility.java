package com.revature.p2.team.lms.review.integration;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.course.service.CourseQueryService;

@Component
public class CourseQueryVisibility implements CourseVisibility {

    private final CourseQueryService courseQueryService;

    public CourseQueryVisibility(CourseQueryService courseQueryService) {
        this.courseQueryService = courseQueryService;
    }

    @Override
    public void requireVisible(Long courseId) {
        courseQueryService.getCourseDetails(courseId);
    }

    @Override
    public Optional<String> findTitle(Long courseId) {
        try {
            return Optional.ofNullable(courseQueryService.getCourseDetails(courseId).title());
        } catch (NotFoundException e) {
            return Optional.empty();
        }
    }
}
