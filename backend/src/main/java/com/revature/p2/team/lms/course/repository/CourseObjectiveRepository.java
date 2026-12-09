package com.revature.p2.team.lms.course.repository;

import com.revature.p2.team.lms.course.model.CourseObjective;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// Reads and saves course_objectives rows.
public interface CourseObjectiveRepository extends JpaRepository<CourseObjective, Long> {

    // A course's active objectives in display order (1, 2, 3, ...).
    List<CourseObjective> findByCourse_IdAndActiveTrueOrderByPositionAsc(Long courseId);
}