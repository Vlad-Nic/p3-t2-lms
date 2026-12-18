package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.domain.Question;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<Question, UUID> {
    Optional<Question> findByIdAndActiveTrue(UUID id);
    List<Question> findByAssessmentIdAndActiveTrueOrderByPositionAsc(UUID assessmentId);
}
