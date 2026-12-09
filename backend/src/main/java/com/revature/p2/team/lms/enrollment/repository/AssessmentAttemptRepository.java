package com.revature.p2.team.lms.enrollment.repository;

import com.revature.p2.team.lms.enrollment.model.AssessmentAttempt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssessmentAttemptRepository
        extends JpaRepository<AssessmentAttempt, Long> {

    Optional<AssessmentAttempt> findByIdAndActiveTrue(
            Long id);

    List<AssessmentAttempt>
            findByAssessment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                    Long assessmentId);

    List<AssessmentAttempt>
            findByEnrollment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                    Long enrollmentId);

    List<AssessmentAttempt>
            findByAssessment_IdAndEnrollment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                    Long assessmentId,
                    Long enrollmentId);

    List<AssessmentAttempt>
            findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                    Long learnerId);

    boolean existsByAssessment_IdAndEnrollment_IdAndPassedTrueAndActiveTrue(
            Long assessmentId,
            Long enrollmentId);
}