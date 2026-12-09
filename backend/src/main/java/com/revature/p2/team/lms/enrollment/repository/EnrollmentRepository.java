package com.revature.p2.team.lms.enrollment.repository;

import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository
        extends JpaRepository<Enrollment, Long> {

    long countByActiveTrue();

    long countByActiveTrueAndStatus(EnrollmentStatus status);

    boolean existsByLearnerIdAndCourseId(
            Long learnerId,
            Long courseId
    );

    // Includes inactive enrollments so a cancelled enrollment can be reactivated.
    Optional<Enrollment> findByLearnerIdAndCourseId(
            Long learnerId,
            Long courseId
    );

    List<Enrollment> findByLearnerId(
            Long learnerId
    );

    Optional<Enrollment> findByLearnerIdAndCourseIdAndActiveTrue(
            Long learnerId,
            Long courseId
    );

    List<Enrollment> findByLearnerIdAndActiveTrue(
            Long learnerId
    );

    List<Enrollment> findByCourseIdAndActiveTrue(Long courseId);
}
