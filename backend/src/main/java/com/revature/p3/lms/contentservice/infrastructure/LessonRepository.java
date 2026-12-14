package com.revature.p3.lms.contentservice.infrastructure;

import com.revature.p3.lms.contentservice.domain.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {

    List<Lesson> findAllByModule_IdOrderByPositionAsc(UUID moduleId);

    boolean existsByIdAndModule_Id(UUID id, UUID moduleId);

    long countByModule_Id(UUID moduleId);

    List<Lesson> findAllByModule_IdAndRequiredTrueOrderByPositionAsc(UUID moduleId);

    List<Lesson> findAllByModule_CourseIdAndRequiredTrue(UUID courseId);

    @Query("""
        select distinct l
        from Lesson l
        left join fetch l.resources
        where l.id = :lessonId
    """)
    Optional<Lesson> findByIdWithResources(@Param("lessonId") UUID lessonId);

    @Query("""
        select l.module.courseId
        from Lesson l
        where l.id = :lessonId
    """)
    Optional<UUID> findCourseIdByLessonId(@Param("lessonId") UUID lessonId);
}
