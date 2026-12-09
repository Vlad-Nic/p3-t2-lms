package com.revature.p2.team.lms.enrollment.repository;

import com.revature.p2.team.lms.enrollment.model.Question;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository
        extends JpaRepository<Question, Long> {

    Optional<Question> 	findByIdAndActiveTrue(
            Long id);

    List<Question>
            findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                    Long assessmentId);

    long countByAssessment_IdAndActiveTrue(
            Long assessmentId);
}