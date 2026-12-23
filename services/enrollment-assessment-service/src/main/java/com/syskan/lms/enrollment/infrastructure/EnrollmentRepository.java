package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.domain.EnrollmentStatus;
import java.util.Set;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enrollment e where e.id = :id")
    Optional<Enrollment> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enrollment e where e.learnerId = :learnerId and e.courseId = :courseId and e.status = :status")
    Optional<Enrollment> findByLearnerCourseStatusForUpdate(@Param("learnerId") UUID learnerId,
            @Param("courseId") UUID courseId, @Param("status") EnrollmentStatus status);

    Optional<Enrollment> findByIdAndLearnerId(UUID id, UUID learnerId);
    List<Enrollment> findByLearnerIdOrderByRequestedAtDesc(UUID learnerId);
    Optional<Enrollment> findByLearnerIdAndCourseIdAndStatusIn(UUID learnerId, UUID courseId, Set<EnrollmentStatus> statuses);
    boolean existsByLearnerIdAndCourseIdAndStatusIn(UUID learnerId, UUID courseId, Set<EnrollmentStatus> statuses);
}
