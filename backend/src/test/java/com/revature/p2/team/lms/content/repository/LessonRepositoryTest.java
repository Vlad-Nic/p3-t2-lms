package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.CourseModule;
import com.revature.p2.team.lms.content.domain.Lesson;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class LessonRepositoryTest {

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private CourseModuleRepository courseModuleRepository;

    // ---------------------------------------------
    // SAVE AND RETRIEVE LESSON
    // ---------------------------------------------

    @Test
    void saveAndRetrieveLesson() {

        CourseModule module = new CourseModule(
            1L,
            "Java Fundamentals",
            "Introduction to Java",
            1,
            10L
        );

        module = courseModuleRepository.save(module);

        Lesson lesson = new Lesson(
            module,
            "Introduction to Variables",
            "Understanding Java variables",
            1,
            true,
            10L
        );

        Lesson saved = lessonRepository.save(lesson);

        assertNotNull(saved.getId());

        assertEquals(
            "Introduction to Variables",
            saved.getTitle()
        );

        assertEquals(
            module.getId(),
            saved.getModule().getId()
        );
    }

    // ---------------------------------------------
    // RETRIEVE LESSONS IN POSITION ORDER
    // ---------------------------------------------

    @Test
    void retrieveLessonsInPositionOrder() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson second = new Lesson(
            module,
            "Loops",
            "Understanding loops",
            2,
            true,
            10L
        );

        Lesson first = new Lesson(
            module,
            "Variables",
            "Understanding variables",
            1,
            true,
            10L
        );

        lessonRepository.save(second);
        lessonRepository.save(first);

        List<Lesson> lessons =
            lessonRepository.findAllByModule_IdOrderByPositionAsc(
                module.getId()
            );

        assertEquals(2, lessons.size());

        assertEquals(
            "Variables",
            lessons.get(0).getTitle()
        );

        assertEquals(
            "Loops",
            lessons.get(1).getTitle()
        );
    }

    // ---------------------------------------------
    // RETRIEVE REQUIRED LESSONS ONLY
    // ---------------------------------------------

    @Test
    void retrieveRequiredLessonsOnly() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson requiredLesson = new Lesson(
            module,
            "Java Variables",
            "Required lesson",
            1,
            true,
            10L
        );

        Lesson optionalLesson = new Lesson(
            module,
            "Additional Reading",
            "Optional lesson",
            2,
            false,
            10L
        );

        lessonRepository.save(requiredLesson);
        lessonRepository.save(optionalLesson);

        List<Lesson> lessons =
            lessonRepository
                .findAllByModule_IdAndRequiredTrueOrderByPositionAsc(
                    module.getId()
                );

        assertEquals(1, lessons.size());

        assertEquals(
            "Java Variables",
            lessons.get(0).getTitle()
        );

        assertTrue(lessons.get(0).isRequired());
    }

    @Test
    void findCourseIdByLessonIdReturnsTheModulesCourse() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(77L, "Module", "Description", 1, 10L)
        );
        Lesson lesson = lessonRepository.save(
            new Lesson(module, "Lesson", "Description", 1, true, 10L)
        );

        assertEquals(77L, lessonRepository.findCourseIdByLessonId(lesson.getId()).orElseThrow());
        assertTrue(lessonRepository.findCourseIdByLessonId(-1L).isEmpty());
    }
}
