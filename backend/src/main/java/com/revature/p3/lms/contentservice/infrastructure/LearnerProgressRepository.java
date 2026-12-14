package com.revature.p3.lms.contentservice.infrastructure;

import com.revature.p3.lms.contentservice.domain.LearnerProgress;
import com.revature.p3.lms.contentservice.domain.ProgressStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LearnerProgressRepository extends JpaRepository<LearnerProgress, UUID> {

    Optional<LearnerProgress> findByLearnerIdAndLesson_Id(UUID learnerId, UUID lessonId);

    List<LearnerProgress> findAllByLearnerId(UUID learnerId);

    List<LearnerProgress> findAllByLesson_Id(UUID lessonId);

    List<LearnerProgress> findAllByLearnerIdAndStatus(UUID learnerId, ProgressStatus status);

    boolean existsByLearnerIdAndLesson_Id(UUID learnerId, UUID lessonId);

    long countByLearnerIdAndStatus(UUID learnerId, ProgressStatus status);
}
