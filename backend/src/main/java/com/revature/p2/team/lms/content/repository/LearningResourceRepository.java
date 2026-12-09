package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.LearningResource;
import com.revature.p2.team.lms.content.domain.ResourceType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LearningResourceRepository
        extends JpaRepository<LearningResource, Long> {

    // Retrieve all resources associated with a lesson, ordered by their display order
    List<LearningResource> findAllByLesson_IdOrderByDisplayOrderAsc(
        Long lessonId
    );

    // Check whether a resource exists within a lesson
    boolean existsByIdAndLesson_Id(
        Long id,
        Long lessonId
    );

    // Count resources associated with a lesson
    long countByLesson_Id(Long lessonId);

    // Retrieve resources of a particular type
    List<LearningResource> findAllByLesson_IdAndResourceType(
        Long lessonId,
        ResourceType resourceType
    );

}
