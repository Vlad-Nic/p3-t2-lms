package com.syskan.lms.course.infrastructure;

import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.domain.CourseStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    // "My courses" for a trainer: WHERE trainer_id = ?  (uses idx_courses_trainer)
    List<Course> findByTrainerId(UUID trainerId);

    boolean existsByCategory_Id(UUID categoryId);

    // GET /courses/manage: one page of a trainer's courses in every status.
    @EntityGraph(attributePaths = "category")
    Page<Course> findByTrainerId(UUID trainerId, Pageable page);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Course> findAll(Pageable page);

    // Catalogue filter: WHERE status = ? AND category_id = ?, one page at a time
    // (uses idx_courses_status_category). Category_Id = "the id inside category".
    Page<Course> findByStatusAndCategory_Id(CourseStatus status, UUID categoryId, Pageable pageable);

    // Containing escapes LIKE wildcards. Fetch categories with the page instead of one query per row.
    @EntityGraph(attributePaths = "category")
    Page<Course> findByStatusAndTitleContainingIgnoreCase(CourseStatus status, String title, Pageable page);

    @EntityGraph(attributePaths = "category")
    Page<Course> findByStatusAndCategory_IdAndTitleContainingIgnoreCase(
            CourseStatus status, UUID categoryId, String title, Pageable page);
}
