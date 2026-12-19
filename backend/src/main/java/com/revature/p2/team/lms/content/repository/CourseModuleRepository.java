package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.CourseModule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {

    List<CourseModule> findAllByCourseIdOrderByPositionAsc(Long courseId);

    boolean existsByIdAndCourseId(Long id, Long courseId);

    long countByCourseId(Long courseId);

    @Query("""
        select distinct cm
        from CourseModule cm
        left join fetch cm.lessons l
        where cm.courseId = :courseId
        order by cm.position asc
    """)
    List<CourseModule> findModulesWithLessonsByCourseId(
        @Param("courseId") Long courseId
    );
    
    @Query("""
    	    select distinct cm
    	    from CourseModule cm
    	    left join fetch cm.lessons
    	    where cm.id = :moduleId
    	""")
    	Optional<CourseModule> findByIdWithLessons(@Param("moduleId") Long moduleId);
}

