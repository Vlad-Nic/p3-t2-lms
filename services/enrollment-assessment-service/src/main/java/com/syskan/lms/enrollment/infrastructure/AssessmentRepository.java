package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.Assessment;
import com.syskan.lms.enrollment.domain.AssessmentStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentRepository extends JpaRepository<Assessment, UUID> {
    Optional<Assessment> findByIdAndActiveTrue(UUID id);

    // Increment the parent version even when only a question changes. A concurrent
    // publication or edit must not silently overwrite the assessment's draft state.
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select a from Assessment a where a.id = :id and a.active = true")
    Optional<Assessment> findForQuestionEdit(@Param("id") UUID id);
    List<Assessment> findByCourseIdAndActiveTrueOrderByCreatedAtDesc(UUID courseId);
    List<Assessment> findByCourseIdAndStatusAndActiveTrue(UUID courseId, AssessmentStatus status);
}
