package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.CourseModule;
import com.revature.p2.team.lms.content.domain.Lesson;
import com.revature.p2.team.lms.content.domain.LearningResource;
import com.revature.p2.team.lms.content.domain.ResourceType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class LearningResourceRepositoryTest {

    @Autowired
    private LearningResourceRepository learningResourceRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private CourseModuleRepository courseModuleRepository;

    // ---------------------------------------------
    // SAVE AND RETRIEVE RESOURCE
    // ---------------------------------------------

    @Test
    void saveAndRetrieveResource() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson lesson = lessonRepository.save(
            new Lesson(
                module,
                "Java Variables",
                "Introduction to variables",
                1,
                true,
                10L
            )
        );

        LearningResource resource = new LearningResource(
            lesson,
            "Java Variables Tutorial",
            "Video explaining Java variables",
            ResourceType.VIDEO,
            "https://example.com/video",
            null,
            "video/mp4",
            1,
            10L
        );

        LearningResource saved =
            learningResourceRepository.save(resource);

        assertNotNull(saved.getId());

        assertEquals(
            "Java Variables Tutorial",
            saved.getTitle()
        );

        assertEquals(
            ResourceType.VIDEO,
            saved.getResourceType()
        );

        assertEquals(
            lesson.getId(),
            saved.getLesson().getId()
        );
    }

    // ---------------------------------------------
    // RETRIEVE RESOURCES IN DISPLAY ORDER
    // ---------------------------------------------

    @Test
    void retrieveResourcesInDisplayOrder() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson lesson = lessonRepository.save(
            new Lesson(
                module,
                "Java Variables",
                "Introduction to variables",
                1,
                true,
                10L
            )
        );

        LearningResource second = new LearningResource(
            lesson,
            "Additional Reading",
            "Supplementary material",
            ResourceType.DOCUMENT,
            "https://example.com/reading",
            "reading.pdf",
            "application/pdf",
            2,
            10L
        );

        LearningResource first = new LearningResource(
            lesson,
            "Introduction Video",
            "Primary learning material",
            ResourceType.VIDEO,
            "https://example.com/video",
            null,
            "video/mp4",
            1,
            10L
        );

        learningResourceRepository.save(second);
        learningResourceRepository.save(first);

        List<LearningResource> resources =
            learningResourceRepository
                .findAllByLesson_IdOrderByDisplayOrderAsc(
                    lesson.getId()
                );

        assertEquals(2, resources.size());

        assertEquals(
            "Introduction Video",
            resources.get(0).getTitle()
        );

        assertEquals(
            "Additional Reading",
            resources.get(1).getTitle()
        );
    }

    // ---------------------------------------------
    // FILTER RESOURCES BY TYPE
    // ---------------------------------------------

    @Test
    void retrieveResourcesByType() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson lesson = lessonRepository.save(
            new Lesson(
                module,
                "Java Variables",
                "Introduction to variables",
                1,
                true,
                10L
            )
        );

        learningResourceRepository.save(
            new LearningResource(
                lesson,
                "Video Tutorial",
                "Java tutorial",
                ResourceType.VIDEO,
                "https://example.com/video",
                null,
                "video/mp4",
                1,
                10L
            )
        );

        learningResourceRepository.save(
            new LearningResource(
                lesson,
                "PDF Guide",
                "Java guide",
                ResourceType.DOCUMENT,
                "https://example.com/guide",
                "guide.pdf",
                "application/pdf",
                2,
                10L
            )
        );

        List<LearningResource> videos =
            learningResourceRepository
                .findAllByLesson_IdAndResourceType(
                    lesson.getId(),
                    ResourceType.VIDEO
                );

        assertEquals(1, videos.size());

        assertEquals(
            ResourceType.VIDEO,
            videos.get(0).getResourceType()
        );
    }
}
