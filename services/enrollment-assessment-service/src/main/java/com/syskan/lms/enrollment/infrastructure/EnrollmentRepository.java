package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.domain.EnrollmentStatus;
import java.util.Set;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {
    Optional<Enrollment> findByIdAndLearnerId(UUID id, UUID learnerId);
    List<Enrollment> findByLearnerIdOrderByRequestedAtDesc(UUID learnerId);
    Optional<Enrollment> findByLearnerIdAndCourseIdAndStatusIn(UUID learnerId, UUID courseId, Set<EnrollmentStatus> statuses);
    boolean existsByLearnerIdAndCourseIdAndStatusIn(UUID learnerId, UUID courseId, Set<EnrollmentStatus> statuses);
}
