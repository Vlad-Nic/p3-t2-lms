package com.syskan.lms.course.infrastructure;

import com.syskan.lms.course.domain.Course;
import com.syskan.lms.course.domain.CourseStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    // "My courses" for a trainer: WHERE trainer_id = ?  (uses idx_courses_trainer)
    List<Course> findByTrainerId(UUID trainerId);

    // Catalogue filter: WHERE status = ? AND category_id = ?, one page at a time
    // (uses idx_courses_status_category). Category_Id = "the id inside category".
    Page<Course> findByStatusAndCategory_Id(CourseStatus status, UUID categoryId, Pageable pageable);
}
