package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.Assessment;
import com.syskan.lms.enrollment.domain.AssessmentStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentRepository extends JpaRepository<Assessment, UUID> {
    Optional<Assessment> findByIdAndActiveTrue(UUID id);
    List<Assessment> findByCourseIdAndActiveTrueOrderByCreatedAtDesc(UUID courseId);
    List<Assessment> findByCourseIdAndStatusAndActiveTrue(UUID courseId, AssessmentStatus status);
}
