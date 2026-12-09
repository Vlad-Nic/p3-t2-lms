package com.revature.p2.team.lms.enrollment.repository;

import com.revature.p2.team.lms.enrollment.model.AttemptAnswer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttemptAnswerRepository
        extends JpaRepository<AttemptAnswer, Long> {

    List<AttemptAnswer>
            findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                    Long attemptId);

    Optional<AttemptAnswer>
            findByAttempt_IdAndQuestion_IdAndActiveTrue(
                    Long attemptId,
                    Long questionId);
}