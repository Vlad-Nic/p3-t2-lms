package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.CourseModule;
import com.revature.p2.team.lms.content.domain.LearnerProgress;
import com.revature.p2.team.lms.content.domain.Lesson;
import com.revature.p2.team.lms.content.domain.ProgressStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class LearnerProgressRepositoryTest {

    @Autowired
    private LearnerProgressRepository learnerProgressRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private CourseModuleRepository courseModuleRepository;

    // ---------------------------------------------
    // SAVE LEARNER PROGRESS
    // ---------------------------------------------

    @Test
    void saveAndRetrieveProgress() {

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

        LearnerProgress progress = new LearnerProgress(
            100L,
            lesson,
            100L
        );

        progress.setProgressPercent(50);
        progress.setStatus(ProgressStatus.IN_PROGRESS);

        LearnerProgress saved =
            learnerProgressRepository.save(progress);

        assertNotNull(saved.getId());

        assertEquals(100L, saved.getLearnerId());

        assertEquals(50, saved.getProgressPercent());

        assertEquals(
            ProgressStatus.IN_PROGRESS,
            saved.getStatus()
        );
    }

    // ---------------------------------------------
    // FIND PROGRESS BY LEARNER AND LESSON
    // ---------------------------------------------

    @Test
    void findProgressByLearnerAndLesson() {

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

        LearnerProgress progress = new LearnerProgress(
            100L,
            lesson,
            100L
        );

        progress.setProgressPercent(75);
        progress.setStatus(ProgressStatus.IN_PROGRESS);

        learnerProgressRepository.save(progress);

        Optional<LearnerProgress> result =
            learnerProgressRepository
                .findByLearnerIdAndLesson_Id(
                    100L,
                    lesson.getId()
                );

        assertTrue(result.isPresent());

        assertEquals(
            75,
            result.get().getProgressPercent()
        );
    }

    // ---------------------------------------------
    // FIND ALL PROGRESS FOR A LEARNER
    // ---------------------------------------------

    @Test
    void findAllProgressForLearner() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson firstLesson = lessonRepository.save(
            new Lesson(
                module,
                "Variables",
                "Java variables",
                1,
                true,
                10L
            )
        );

        Lesson secondLesson = lessonRepository.save(
            new Lesson(
                module,
                "Loops",
                "Java loops",
                2,
                true,
                10L
            )
        );

        learnerProgressRepository.save(
            new LearnerProgress(100L, firstLesson, 100L)
        );

        learnerProgressRepository.save(
            new LearnerProgress(100L, secondLesson, 100L)
        );

        List<LearnerProgress> progress =
            learnerProgressRepository.findAllByLearnerId(100L);

        assertEquals(2, progress.size());
    }

    // ---------------------------------------------
    // FIND ALL PROGRESS FOR A LESSON
    // ---------------------------------------------

    @Test
    void findAllProgressForLesson() {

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

        learnerProgressRepository.save(
            new LearnerProgress(100L, lesson, 100L)
        );

        learnerProgressRepository.save(
            new LearnerProgress(200L, lesson, 100L)
        );

        List<LearnerProgress> progress =
            learnerProgressRepository.findAllByLesson_Id(
                lesson.getId()
            );

        assertEquals(2, progress.size());
    }

    // ---------------------------------------------
    // FILTER PROGRESS BY STATUS
    // ---------------------------------------------

    @Test
    void findProgressByLearnerAndStatus() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson firstLesson = lessonRepository.save(
            new Lesson(
                module,
                "Variables",
                "Java variables",
                1,
                true,
                10L
            )
        );

        Lesson secondLesson = lessonRepository.save(
            new Lesson(
                module,
                "Loops",
                "Java loops",
                2,
                true,
                10L
            )
        );

        LearnerProgress completed = new LearnerProgress(
            100L,
            firstLesson,
            100L
        );

        completed.setProgressPercent(100);
        completed.setStatus(ProgressStatus.COMPLETED);

        LearnerProgress inProgress = new LearnerProgress(
            100L,
            secondLesson,
            100L
        );

        inProgress.setProgressPercent(50);
        inProgress.setStatus(ProgressStatus.IN_PROGRESS);

        learnerProgressRepository.save(completed);
        learnerProgressRepository.save(inProgress);

        List<LearnerProgress> results =
            learnerProgressRepository.findAllByLearnerIdAndStatus(
                100L,
                ProgressStatus.COMPLETED
            );

        assertEquals(1, results.size());

        assertEquals(
            ProgressStatus.COMPLETED,
            results.get(0).getStatus()
        );
    }

    // ---------------------------------------------
    // COUNT COMPLETED LESSONS
    // ---------------------------------------------

    @Test
    void countCompletedLessons() {

        CourseModule module = courseModuleRepository.save(
            new CourseModule(
                1L,
                "Java Fundamentals",
                "Introduction to Java",
                1,
                10L
            )
        );

        Lesson firstLesson = lessonRepository.save(
            new Lesson(
                module,
                "Variables",
                "Java variables",
                1,
                true,
                10L
            )
        );

        Lesson secondLesson = lessonRepository.save(
            new Lesson(
                module,
                "Loops",
                "Java loops",
                2,
                true,
                10L
            )
        );

        LearnerProgress first = new LearnerProgress(
            100L,
            firstLesson,
            100L
        );

        first.setProgressPercent(100);
        first.setStatus(ProgressStatus.COMPLETED);

        LearnerProgress second = new LearnerProgress(
            100L,
            secondLesson,
            100L
        );

        second.setProgressPercent(50);
        second.setStatus(ProgressStatus.IN_PROGRESS);

        learnerProgressRepository.save(first);
        learnerProgressRepository.save(second);

        long completedCount =
            learnerProgressRepository.countByLearnerIdAndStatus(
                100L,
                ProgressStatus.COMPLETED
            );

        assertEquals(1L, completedCount);
    }
}
