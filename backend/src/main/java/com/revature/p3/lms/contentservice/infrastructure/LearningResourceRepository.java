package com.revature.p3.lms.contentservice.infrastructure;

import com.revature.p3.lms.contentservice.domain.LearningResource;
import com.revature.p3.lms.contentservice.domain.ResourceType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LearningResourceRepository extends JpaRepository<LearningResource, UUID> {

    List<LearningResource> findAllByLesson_IdOrderByDisplayOrderAsc(UUID lessonId);

    boolean existsByIdAndLesson_Id(UUID id, UUID lessonId);

    long countByLesson_Id(UUID lessonId);

    List<LearningResource> findAllByLesson_IdAndResourceType(UUID lessonId, ResourceType resourceType);
}
