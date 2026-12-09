package com.revature.p2.team.lms.course.repository;

import com.revature.p2.team.lms.course.enums.CourseStatus;
import com.revature.p2.team.lms.course.model.Course;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

// Reads and saves courses rows. Only the course module uses this repository;
// other modules must go through the course service.
public interface CourseRepository extends JpaRepository<Course, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.id = :courseId AND c.active = TRUE")
    Optional<Course> findActiveForUpdate(@Param("courseId") Long courseId);

    // The catalogue: active courses with one status (normally PUBLISHED), one page at a time.
    Page<Course> findByStatusAndActiveTrue(CourseStatus status, Pageable pageable);

    // A trainer's own active courses, including drafts.
    List<Course> findByTrainerIdAndActiveTrue(Long trainerId);

    // How many active courses still use a category, so the service can refuse
    // to deactivate a category that is in use. "Category_Id" means category.id.
    long countByCategory_IdAndActiveTrue(Long categoryId);

    // How many courses are not soft-deleted (any status). Used by the
    // Module 6 reporting dashboard through CourseStatistics.
    long countByActiveTrue();

    // "Manage courses" list (Step 19): every active course, any status (admin) ...
    Page<Course> findByActiveTrue(Pageable pageable);

    // ... or only one trainer's active courses, any status (trainer).
    Page<Course> findByTrainerIdAndActiveTrue(Long trainerId, Pageable pageable);

    // Catalogue search (Step 17): active courses with one status, optionally in
    // one category, optionally matching a lower-case LIKE pattern on the title
    // or description. A null parameter means "no filter".
    // LEFT JOIN so courses without a category are not dropped when no
    // category filter is given. '!' escapes % and _ typed by the user.
    @Query("""
            SELECT c FROM Course c LEFT JOIN c.category cat
            WHERE c.active = TRUE AND c.status = :status
              AND (:categoryId IS NULL OR cat.id = :categoryId)
              AND (:pattern IS NULL
                   OR LOWER(c.title) LIKE :pattern ESCAPE '!'
                   OR LOWER(c.description) LIKE :pattern ESCAPE '!')
            """)
    Page<Course> searchCatalogue(@Param("status") CourseStatus status,
                                 @Param("categoryId") Long categoryId,
                                 @Param("pattern") String pattern,
                                 Pageable pageable);
}
