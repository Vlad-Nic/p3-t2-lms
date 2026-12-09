package com.revature.p2.team.lms.enrollment.repository;

import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionOptionRepository
        extends JpaRepository<QuestionOption, Long> {

    Optional<QuestionOption> findByIdAndActiveTrue(
            Long id);

    List<QuestionOption>
            findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                    Long questionId);

    long countByQuestion_IdAndActiveTrue(
            Long questionId);

    long countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
            Long questionId);
}