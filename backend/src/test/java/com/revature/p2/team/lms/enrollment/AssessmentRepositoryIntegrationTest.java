package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;
import com.revature.p2.team.lms.enrollment.model.*;
import com.revature.p2.team.lms.enrollment.repository.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:assessment_repository_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.sql.init.mode=never"
})

class AssessmentRepositoryIntegrationTest {

        @Autowired
        private AssessmentRepository assessmentRepository;

        @Autowired
        private QuestionRepository questionRepository;

        @Autowired
        private QuestionOptionRepository questionOptionRepository;

        @Autowired
        private EnrollmentRepository enrollmentRepository;

        @Autowired
        private AssessmentAttemptRepository assessmentAttemptRepository;

        @Autowired
        private AttemptAnswerRepository attemptAnswerRepository;

        private Assessment assessment;

        @BeforeEach
        void setUp() {

                assessment = assessmentRepository.save(
                                new Assessment(100L, "Java Fundamentals"));
        }

        @Test
        void findByIdAndActiveTrue_shouldReturnActiveAssessment() {

                var result = assessmentRepository
                                .findByIdAndActiveTrue(assessment.getId());

                assertTrue(result.isPresent());

                assertEquals(
                                assessment.getId(),
                                result.get().getId());
        }

        @Test
        void findByIdAndActiveTrue_shouldExcludeInactiveAssessment() {

                assessment.setActive(false);
                assessmentRepository.saveAndFlush(assessment);

                var result = assessmentRepository
                                .findByIdAndActiveTrue(assessment.getId());

                assertTrue(result.isEmpty());
        }

        @Test
        void findByCourseIdAndActiveTrue_shouldFilterByCourse() {

                assessmentRepository.save(
                                new Assessment(200L, "Different course"));

                List<Assessment> result = assessmentRepository
                                .findByCourseIdAndActiveTrue(100L);

                assertEquals(1, result.size());

                assertEquals(
                                assessment.getId(),
                                result.getFirst().getId());
        }

        @Test
        void findByCourseIdAndStatusAndActiveTrue_shouldFilterPublished() {

                assessment.setStatus(AssessmentStatus.PUBLISHED);
                assessmentRepository.save(assessment);

                assessmentRepository.save(
                                new Assessment(100L, "Draft assessment"));

                Assessment inactiveAssessment = new Assessment(100L, "Inactive assessment");

                inactiveAssessment.setStatus(AssessmentStatus.PUBLISHED);
                inactiveAssessment.setActive(false);

                assessmentRepository.save(inactiveAssessment);

                List<Assessment> result = assessmentRepository
                                .findByCourseIdAndStatusAndActiveTrue(
                                                100L, AssessmentStatus.PUBLISHED);

                assertEquals(1, result.size());

                assertEquals(
                                assessment.getId(),
                                result.getFirst().getId());
        }

        @Test
        void findQuestions_shouldReturnActiveQuestionsInDisplayOrder() {

                questionRepository.save(
                                new Question(assessment, "Question 3", 3));

                questionRepository.save(
                                new Question(assessment, "Question 1", 1));

                questionRepository.save(
                                new Question(assessment, "Question 2", 2));

                Question inactiveQuestion = new Question(assessment, "Inactive question", 4);

                inactiveQuestion.setActive(false);

                questionRepository.save(inactiveQuestion);

                List<Question> result = questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessment.getId());

                assertEquals(3, result.size());

                assertEquals(1, result.get(0).getDisplayOrder());
                assertEquals(2, result.get(1).getDisplayOrder());
                assertEquals(3, result.get(2).getDisplayOrder());
        }

        @Test
        void countQuestions_shouldCountOnlyActiveQuestions() {

                questionRepository.save(
                                new Question(assessment, "Question 1", 1));

                Question inactiveQuestion = new Question(assessment, "Question 2", 2);

                inactiveQuestion.setActive(false);

                questionRepository.save(inactiveQuestion);

                long count = questionRepository
                                .countByAssessment_IdAndActiveTrue(
                                                assessment.getId());

                assertEquals(1L, count);
        }

        @Test
        void findOptions_shouldReturnActiveOptionsInDisplayOrder() {

                Question question = questionRepository.save(
                                new Question(assessment, "Sample question", 1));

                questionOptionRepository.save(
                                new QuestionOption(question, "Option 2", false, 2));

                questionOptionRepository.save(
                                new QuestionOption(question, "Option 1", true, 1));

                QuestionOption inactiveOption = new QuestionOption(
                                question, "Inactive option", false, 3);

                inactiveOption.setActive(false);

                questionOptionRepository.save(inactiveOption);

                List<QuestionOption> result = questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                question.getId());

                assertEquals(2, result.size());

                assertEquals(1, result.get(0).getDisplayOrder());
                assertEquals(2, result.get(1).getDisplayOrder());
        }

        @Test
        void countCorrectOptions_shouldExcludeInactiveOptions() {

                Question question = questionRepository.save(
                                new Question(assessment, "Sample question", 1));

                questionOptionRepository.save(
                                new QuestionOption(question, "Correct", true, 1));

                questionOptionRepository.save(
                                new QuestionOption(question, "Incorrect", false, 2));

                QuestionOption inactiveCorrectOption = new QuestionOption(
                                question, "Inactive correct", true, 3);

                inactiveCorrectOption.setActive(false);

                questionOptionRepository.save(inactiveCorrectOption);

                long totalOptions = questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(
                                                question.getId());

                long correctOptions = questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                question.getId());

                assertEquals(2L, totalOptions);
                assertEquals(1L, correctOptions);
        }

        @Test
        void findAttempts_shouldReturnOnlyRequestedLearnersAttempts() {

                Enrollment enrollment = enrollmentRepository.save(
                                new Enrollment(10L, 100L));

                Enrollment otherEnrollment = enrollmentRepository.save(
                                new Enrollment(20L, 100L));

                assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, enrollment, 8, 10));

                assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, otherEnrollment, 9, 10));

                List<AssessmentAttempt> result = assessmentAttemptRepository
                                .findByEnrollment_LearnerIdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                                                10L);

                assertEquals(1, result.size());

                assertEquals(
                                10L,
                                result.getFirst()
                                                .getEnrollment()
                                                .getLearnerId());
        }

        @Test
        void findAttempts_shouldExcludeInactiveAttempts() {

                Enrollment enrollment = enrollmentRepository.save(
                                new Enrollment(10L, 100L));

                assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, enrollment, 8, 10));

                AssessmentAttempt inactiveAttempt = new AssessmentAttempt(
                                assessment, enrollment, 5, 10);

                inactiveAttempt.setActive(false);

                assessmentAttemptRepository.save(inactiveAttempt);

                List<AssessmentAttempt> result = assessmentAttemptRepository
                                .findByAssessment_IdAndEnrollment_IdAndActiveTrueOrderBySubmittedAtDescIdDesc(
                                                assessment.getId(),
                                                enrollment.getId());

                assertEquals(1, result.size());
                assertEquals(8, result.getFirst().getScore());
        }

        @Test
        void existsPassedAttempt_shouldReturnTrueWhenLearnerPassed() {

                Enrollment enrollment = enrollmentRepository.save(
                                new Enrollment(10L, 100L));

                assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, enrollment, 8, 10));

                boolean passed = assessmentAttemptRepository
                                .existsByAssessment_IdAndEnrollment_IdAndPassedTrueAndActiveTrue(
                                                assessment.getId(),
                                                enrollment.getId());

                assertTrue(passed);
        }

        @Test
        void existsPassedAttempt_shouldReturnFalseWhenLearnerFailed() {

                Enrollment enrollment = enrollmentRepository.save(
                                new Enrollment(10L, 100L));

                assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, enrollment, 4, 10));

                boolean passed = assessmentAttemptRepository
                                .existsByAssessment_IdAndEnrollment_IdAndPassedTrueAndActiveTrue(
                                                assessment.getId(),
                                                enrollment.getId());

                assertFalse(passed);
        }

        @Test
        void findAnswers_shouldReturnAnswersForAttempt() {

                Enrollment enrollment = enrollmentRepository.save(
                                new Enrollment(10L, 100L));

                Question question = questionRepository.save(
                                new Question(assessment, "Sample question", 1));

                QuestionOption option = questionOptionRepository.save(
                                new QuestionOption(question, "Correct", true, 1));

                AssessmentAttempt attempt = assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, enrollment, 1, 1));

                attemptAnswerRepository.save(
                                new AttemptAnswer(attempt, question, option));

                List<AttemptAnswer> result = attemptAnswerRepository
                                .findByAttempt_IdAndActiveTrueOrderByQuestion_DisplayOrderAscIdAsc(
                                                attempt.getId());

                assertEquals(1, result.size());
                assertEquals(1, result.getFirst().getAwardedPoints());

                assertEquals(
                                question.getId(),
                                result.getFirst().getQuestion().getId());
        }

        @Test
        void findAnswer_shouldReturnAnswerForSpecificQuestion() {

                Enrollment enrollment = enrollmentRepository.save(
                                new Enrollment(10L, 100L));

                Question question = questionRepository.save(
                                new Question(assessment, "Sample question", 1));

                QuestionOption option = questionOptionRepository.save(
                                new QuestionOption(question, "Correct", true, 1));

                AssessmentAttempt attempt = assessmentAttemptRepository.save(
                                new AssessmentAttempt(
                                                assessment, enrollment, 1, 1));

                AttemptAnswer answer = attemptAnswerRepository.save(
                                new AttemptAnswer(attempt, question, option));

                var result = attemptAnswerRepository
                                .findByAttempt_IdAndQuestion_IdAndActiveTrue(
                                                attempt.getId(),
                                                question.getId());

                assertTrue(result.isPresent());

                assertEquals(
                                answer.getId(),
                                result.get().getId());
        }
}