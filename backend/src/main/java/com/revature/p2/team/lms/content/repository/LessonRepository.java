package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LessonRepository
        extends JpaRepository<Lesson, Long> {

    // Retrieve all lessons belonging to a module, ordered by their position
    List<Lesson> findAllByModule_IdOrderByPositionAsc(
        Long moduleId
    );

    // Check whether a lesson exists within a module
    boolean existsByIdAndModule_Id(
        Long id,
        Long moduleId
    );

    // Count the lessons belonging to a module
    long countByModule_Id(Long moduleId);

    // Retrieve all required lessons within a module
    List<Lesson> findAllByModule_IdAndRequiredTrueOrderByPositionAsc(
        Long moduleId
    );
    
 // Retrieve all required lessons belonging to a course
    List<Lesson> findAllByModule_CourseIdAndRequiredTrue(
        Long courseId
    );
    
    @Query("""
    	    select distinct l
    	    from Lesson l
    	    left join fetch l.resources
    	    where l.id = :lessonId
    	""")
    	Optional<Lesson> findByIdWithResources(@Param("lessonId") Long lessonId);

    @Query("select l.module.courseId from Lesson l where l.id = :lessonId")
    Optional<Long> findCourseIdByLessonId(@Param("lessonId") Long lessonId);

}
