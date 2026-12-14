package com.revature.p3.lms.contentservice.infrastructure;

import com.revature.p3.lms.contentservice.domain.CourseModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseModuleRepository extends JpaRepository<CourseModule, UUID> {

    List<CourseModule> findAllByCourseIdOrderByPositionAsc(UUID courseId);

    boolean existsByIdAndCourseId(UUID id, UUID courseId);

    long countByCourseId(UUID courseId);

    @Query("""
        select distinct cm
        from CourseModule cm
        left join fetch cm.lessons l
        where cm.courseId = :courseId
        order by cm.position asc
    """)
    List<CourseModule> findModulesWithLessonsByCourseId(@Param("courseId") UUID courseId);

    @Query("""
        select distinct cm
        from CourseModule cm
        left join fetch cm.lessons
        where cm.id = :moduleId
    """)
    Optional<CourseModule> findByIdWithLessons(@Param("moduleId") UUID moduleId);
}

