package com.revature.p2.team.lms.review.integration;

import java.util.Optional;

public interface CourseVisibility {

    void requireVisible(Long courseId);

    Optional<String> findTitle(Long courseId);
}
