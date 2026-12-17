package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.AssessmentAttempt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, UUID> {
    Optional<AssessmentAttempt> findByIdAndLearnerId(UUID id, UUID learnerId);
    List<AssessmentAttempt> findByLearnerIdOrderBySubmittedAtDesc(UUID learnerId);
    List<AssessmentAttempt> findByAssessmentIdOrderBySubmittedAtDesc(UUID assessmentId);
    List<AssessmentAttempt> findByEnrollmentIdOrderBySubmittedAtDesc(UUID enrollmentId);
}
