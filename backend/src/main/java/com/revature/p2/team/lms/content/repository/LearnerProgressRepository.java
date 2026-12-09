package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.LearnerProgress;
import com.revature.p2.team.lms.content.domain.ProgressStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LearnerProgressRepository
        extends JpaRepository<LearnerProgress, Long> {

    // Find a learner's progress for a specific lesson
    Optional<LearnerProgress> findByLearnerIdAndLesson_Id(
        Long learnerId,
        Long lessonId
    );

    // Retrieve all progress records belonging to a learner
    List<LearnerProgress> findAllByLearnerId(Long learnerId);

    // Retrieve all progress records for a particular lesson
    List<LearnerProgress> findAllByLesson_Id(Long lessonId);

    // Retrieve progress records for a learner filtered by their progress status
    List<LearnerProgress> findAllByLearnerIdAndStatus(
        Long learnerId,
        ProgressStatus status
    );

    // Check whether a learner already has a progress record for a particular lesson
    boolean existsByLearnerIdAndLesson_Id(
        Long learnerId,
        Long lessonId
    );

    // Count completed lessons for a learner
    long countByLearnerIdAndStatus(
        Long learnerId,
        ProgressStatus status
    );

}
