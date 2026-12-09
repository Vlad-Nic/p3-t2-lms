package com.revature.p2.team.lms.course.repository;

import com.revature.p2.team.lms.course.model.CoursePrerequisite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

// Reads and saves course_prerequisites rows.
public interface CoursePrerequisiteRepository extends JpaRepository<CoursePrerequisite, Long> {

    // The active courses that must be completed before this course.
    List<CoursePrerequisite> findByCourse_IdAndActiveTrue(Long courseId);

    // Finds a link even if it was deactivated. The pair is unique in the
    // database, so the service reactivates the old row instead of inserting.
    Optional<CoursePrerequisite> findByCourse_IdAndPrerequisiteCourse_Id(Long courseId, Long prerequisiteCourseId);
}
