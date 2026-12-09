package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import com.revature.p2.team.lms.enrollment.dto.TrainerAssessmentDetailResponse;
import com.revature.p2.team.lms.enrollment.service.AssessmentService;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;

import com.revature.p2.team.lms.enrollment.exception.AssessmentNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentStateException;
import com.revature.p2.team.lms.enrollment.exception.QuestionNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.QuestionOptionNotFoundException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentConfigurationException;
import com.revature.p2.team.lms.enrollment.exception.InvalidAssessmentInputException;

import com.revature.p2.team.lms.enrollment.repository.AssessmentRepository;
import com.revature.p2.team.lms.enrollment.repository.QuestionRepository;
import com.revature.p2.team.lms.enrollment.repository.QuestionOptionRepository;

import org.springframework.test.util.ReflectionTestUtils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

        @Mock
        private AssessmentRepository assessmentRepository;

        @Mock
        private QuestionRepository questionRepository;

        @Mock
        private QuestionOptionRepository questionOptionRepository;

        @Mock
        private org.springframework.context.ApplicationEventPublisher eventPublisher;

        @InjectMocks
        private AssessmentService assessmentService;

        private final Long courseId = 100L;
        private final Long assessmentId = 1L;

        private final String title = "Java Fundamentals";
        private final String description = "Complete all questions.";

        private final Long questionId = 2L;
        private final Long optionId = 3L;

        private final String questionText = "Which keyword is used for inheritance?";

        private final Assessment draftAssessment = new Assessment(courseId, title);

        private final Question question = new Question(draftAssessment, questionText, 1);

        private final QuestionOption option = new QuestionOption(question, "extends", true, 1);

        private void mockAssessmentForPublication() {

                ReflectionTestUtils.setField(draftAssessment, "id", assessmentId);

                ReflectionTestUtils.setField(question, "id", questionId);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(assessmentId))
                                .thenReturn(List.of(question));
        }

        @Test
        void createAssessment_shouldSaveDraftAssessment() {

                when(assessmentRepository.save(any(Assessment.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Assessment result = assessmentService.createAssessment(
                                courseId, title, description, 70);

                assertNotNull(result);
                assertEquals(courseId, result.getCourseId());
                assertEquals(title, result.getTitle());
                assertEquals(description, result.getDescription());
                assertEquals(70, result.getPassingPercentage());
                assertEquals(AssessmentStatus.DRAFT, result.getStatus());
                assertTrue(result.isActive());

                verify(assessmentRepository).save(any(Assessment.class));
        }

        @Test
        void createAssessment_shouldRejectBlankTitle() {

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.createAssessment(
                                                courseId, " ", description, 70));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void createAssessment_shouldRejectNullTitle() {

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.createAssessment(
                                                courseId, null, description, 70));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void createAssessment_shouldRejectInvalidPassingPercentage() {

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.createAssessment(
                                                courseId, title, description, 101));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void createAssessment_shouldRejectNullCourseId() {

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.createAssessment(
                                                null, title, description, 70));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void createAssessment_shouldRejectTitleExceedingMaximumLength() {

                String longTitle = "A".repeat(256);

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.createAssessment(
                                                courseId, longTitle, description, 70));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void getAssessment_shouldReturnActiveAssessment() {

                Assessment assessment = new Assessment(courseId, title);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                Assessment result = assessmentService.getAssessment(assessmentId);

                assertSame(assessment, result);
        }

        @Test
        void getAssessment_shouldThrowExceptionWhenNotFound() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.getAssessment(assessmentId));
        }

        @Test
        void getCourseAssessments_shouldReturnAssessments() {

                Assessment assessment = new Assessment(courseId, title);

                when(assessmentRepository
                                .findByCourseIdAndActiveTrue(courseId))
                                .thenReturn(List.of(assessment));

                List<Assessment> result = assessmentService.getCourseAssessments(courseId);

                assertEquals(1, result.size());
                assertSame(assessment, result.getFirst());
        }

        @Test
        void getCourseAssessments_shouldReturnEmptyList() {

                when(assessmentRepository
                                .findByCourseIdAndActiveTrue(courseId))
                                .thenReturn(List.of());

                List<Assessment> result = assessmentService.getCourseAssessments(courseId);

                assertTrue(result.isEmpty());
        }

        @Test
        void getPublishedAssessments_shouldReturnPublishedAssessments() {

                Assessment assessment = new Assessment(courseId, title);
                assessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentRepository
                                .findByCourseIdAndStatusAndActiveTrue(
                                                courseId, AssessmentStatus.PUBLISHED))
                                .thenReturn(List.of(assessment));

                List<Assessment> result = assessmentService.getPublishedAssessments(courseId);

                assertEquals(1, result.size());

                assertEquals(
                                AssessmentStatus.PUBLISHED,
                                result.getFirst().getStatus());
        }

        @Test
        void updateAssessment_shouldUpdateDraftAssessment() {

                Assessment assessment = new Assessment(courseId, title);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                when(assessmentRepository.save(assessment))
                                .thenReturn(assessment);

                Assessment result = assessmentService.updateAssessment(
                                assessmentId,
                                "Advanced Java",
                                "Updated description",
                                80);

                assertEquals("Advanced Java", result.getTitle());
                assertEquals("Updated description", result.getDescription());
                assertEquals(80, result.getPassingPercentage());

                assertEquals(
                                AssessmentStatus.DRAFT,
                                result.getStatus());

                verify(assessmentRepository).save(assessment);
        }

        @Test
        void updateAssessment_shouldRejectPublishedAssessment() {

                Assessment assessment = new Assessment(courseId, title);
                assessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.updateAssessment(
                                                assessmentId, "Updated title", description, 80));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void updateAssessment_shouldRejectClosedAssessment() {

                Assessment assessment = new Assessment(courseId, title);
                assessment.setStatus(AssessmentStatus.CLOSED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.updateAssessment(
                                                assessmentId, "Updated title", description, 80));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void updateAssessment_shouldRejectBlankTitle() {

                Assessment assessment = new Assessment(courseId, title);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.updateAssessment(
                                                assessmentId, "", description, 80));

                assertEquals(title, assessment.getTitle());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void updateAssessment_shouldRejectInvalidPassingPercentage() {

                Assessment assessment = new Assessment(courseId, title);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.updateAssessment(
                                                assessmentId, "Updated title", description, -1));

                assertEquals(title, assessment.getTitle());
                assertEquals(70, assessment.getPassingPercentage());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void softDeleteAssessment_shouldDeactivateDraftAssessment() {

                Assessment assessment = new Assessment(courseId, title);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assessmentService.softDeleteAssessment(assessmentId);

                assertFalse(assessment.isActive());

                assertEquals(
                                AssessmentStatus.DRAFT,
                                assessment.getStatus());

                verify(assessmentRepository).save(assessment);
        }

        @Test
        void softDeleteAssessment_shouldRejectPublishedAssessment() {

                Assessment assessment = new Assessment(courseId, title);
                assessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.softDeleteAssessment(assessmentId));

                assertTrue(assessment.isActive());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void softDeleteAssessment_shouldRejectClosedAssessment() {

                Assessment assessment = new Assessment(courseId, title);
                assessment.setStatus(AssessmentStatus.CLOSED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(assessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.softDeleteAssessment(assessmentId));

                assertTrue(assessment.isActive());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void softDeleteAssessment_shouldRejectMissingAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.softDeleteAssessment(assessmentId));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void addQuestion_shouldSaveQuestionForDraftAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository.save(any(Question.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Question result = assessmentService.addQuestion(
                                assessmentId, questionText, 5, 1);

                assertSame(draftAssessment, result.getAssessment());
                assertEquals(questionText, result.getQuestionText());
                assertEquals(5, result.getPoints());
                assertEquals(1, result.getDisplayOrder());
                assertTrue(result.isActive());

                verify(questionRepository).save(any(Question.class));
        }

        @Test
        void addQuestion_shouldRejectPublishedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.addQuestion(
                                                assessmentId, questionText, 5, 1));

                verify(questionRepository, never()).save(any());
        }

        @Test
        void addQuestion_shouldRejectBlankQuestionText() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.addQuestion(
                                                assessmentId, " ", 5, 1));

                verify(questionRepository, never()).save(any());
        }

        @Test
        void addQuestion_shouldRejectInvalidPoints() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.addQuestion(
                                                assessmentId, questionText, 0, 1));

                verify(questionRepository, never()).save(any());
        }

        @Test
        void addQuestion_shouldRejectInvalidDisplayOrder() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.addQuestion(
                                                assessmentId, questionText, 5, 0));

                verify(questionRepository, never()).save(any());
        }

        @Test
        void getQuestions_shouldReturnActiveQuestions() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of(question));

                List<Question> result = assessmentService.getQuestions(assessmentId);

                assertEquals(1, result.size());
                assertSame(question, result.getFirst());
        }

        @Test
        void getQuestions_shouldReturnEmptyList() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of());

                assertTrue(
                                assessmentService.getQuestions(assessmentId)
                                                .isEmpty());
        }

        @Test
        void getQuestions_shouldRejectMissingAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.getQuestions(assessmentId));

                verifyNoInteractions(questionRepository);
        }

        @Test
        void updateQuestion_shouldUpdateQuestionDetails() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                when(questionRepository.save(question))
                                .thenReturn(question);

                Question result = assessmentService.updateQuestion(
                                questionId, "Updated question", 10, 2);

                assertEquals("Updated question", result.getQuestionText());
                assertEquals(10, result.getPoints());
                assertEquals(2, result.getDisplayOrder());

                verify(questionRepository).save(question);
        }

        @Test
        void updateQuestion_shouldRejectPublishedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.PUBLISHED);

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.updateQuestion(
                                                questionId, "Updated question", 10, 2));

                verify(questionRepository, never()).save(any());
        }

        @Test
        void updateQuestion_shouldRejectMissingQuestion() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.updateQuestion(
                                                questionId, "Updated question", 10, 2));
        }

        @Test
        void updateQuestion_shouldRejectInvalidPointsWithoutChangingQuestion() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.updateQuestion(
                                                questionId, "Updated question", -1, 2));

                assertEquals(questionText, question.getQuestionText());
                assertEquals(1, question.getPoints());
                assertEquals(1, question.getDisplayOrder());

                verify(questionRepository, never()).save(any());
        }

        @Test
        void updateQuestion_shouldRejectInactiveParentAssessment() {

                draftAssessment.setActive(false);

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.updateQuestion(
                                                questionId, "Updated question", 5, 1));

                verify(questionRepository, never()).save(any());
        }

        @Test
        void softDeleteQuestion_shouldDeactivateQuestionAndOptions() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                when(questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                questionId))
                                .thenReturn(List.of(option));

                assessmentService.softDeleteQuestion(questionId);

                assertFalse(question.isActive());
                assertFalse(option.isActive());

                verify(questionRepository).save(question);
                verify(questionOptionRepository).saveAll(List.of(option));
        }

        @Test
        void softDeleteQuestion_shouldRejectClosedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.CLOSED);

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.softDeleteQuestion(questionId));

                assertTrue(question.isActive());

                verify(questionRepository, never()).save(any());
                verifyNoInteractions(questionOptionRepository);
        }

        @Test
        void softDeleteQuestion_shouldRejectMissingQuestion() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.softDeleteQuestion(questionId));
        }

        @Test
        void addQuestionOption_shouldRejectSecondCorrectOptionBeforeSaving() {
                when(questionRepository.findByIdAndActiveTrue(questionId)).thenReturn(Optional.of(question));
                when(questionOptionRepository.findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(questionId))
                                .thenReturn(List.of(option));
                var error = assertThrows(InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.addQuestionOption(questionId, "another", true, 2));
                assertEquals("A question can have only one correct answer. Unmark the existing correct answer first.", error.getMessage());
                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void updateQuestionOption_shouldRejectSecondCorrectOptionWithoutMutatingOption() {
                ReflectionTestUtils.setField(question, "id", questionId);
                ReflectionTestUtils.setField(option, "id", optionId);
                var second = new QuestionOption(question, "incorrect", false, 2);
                ReflectionTestUtils.setField(second, "id", 4L);
                when(questionOptionRepository.findByIdAndActiveTrue(4L)).thenReturn(Optional.of(second));
                when(questionOptionRepository.findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(questionId))
                                .thenReturn(List.of(option, second));
                assertThrows(InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.updateQuestionOption(4L, "changed", true, 3));
                assertEquals("incorrect", second.getOptionText());
                assertFalse(second.isCorrect());
                assertEquals(2, second.getDisplayOrder());
                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void updateQuestionOption_shouldAllowEditingExistingCorrectOption() {
                ReflectionTestUtils.setField(question, "id", questionId);
                ReflectionTestUtils.setField(option, "id", optionId);
                when(questionOptionRepository.findByIdAndActiveTrue(optionId)).thenReturn(Optional.of(option));
                when(questionOptionRepository.findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(questionId))
                                .thenReturn(List.of(option));
                when(questionOptionRepository.save(option)).thenReturn(option);
                assertTrue(assessmentService.updateQuestionOption(optionId, "revised", true, 1).isCorrect());
                assertEquals("revised", option.getOptionText());
        }

        @Test
        void addQuestionOption_shouldSaveOption() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                when(questionOptionRepository.save(any(QuestionOption.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                QuestionOption result = assessmentService.addQuestionOption(
                                questionId, "extends", true, 1);

                assertSame(question, result.getQuestion());
                assertEquals("extends", result.getOptionText());
                assertTrue(result.isCorrect());
                assertTrue(result.isActive());
                assertEquals(1, result.getDisplayOrder());

                verify(questionOptionRepository)
                                .save(any(QuestionOption.class));
        }

        @Test
        void addQuestionOption_shouldRejectPublishedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.PUBLISHED);

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.addQuestionOption(
                                                questionId, "extends", true, 1));

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void addQuestionOption_shouldRejectBlankOptionText() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.addQuestionOption(
                                                questionId, "", true, 1));

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void addQuestionOption_shouldRejectInvalidDisplayOrder() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.addQuestionOption(
                                                questionId, "extends", true, 0));

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void addQuestionOption_shouldRejectMissingQuestion() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.addQuestionOption(
                                                questionId, "extends", true, 1));

                verifyNoInteractions(questionOptionRepository);
        }

        @Test
        void getQuestionOptions_shouldReturnActiveOptions() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                when(questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                questionId))
                                .thenReturn(List.of(option));

                List<QuestionOption> result = assessmentService.getQuestionOptions(questionId);

                assertEquals(1, result.size());
                assertSame(option, result.getFirst());
        }

        @Test
        void getQuestionOptions_shouldReturnEmptyList() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                when(questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                questionId))
                                .thenReturn(List.of());

                assertTrue(
                                assessmentService.getQuestionOptions(questionId)
                                                .isEmpty());
        }

        @Test
        void getQuestionOptions_shouldRejectMissingQuestion() {

                when(questionRepository
                                .findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.getQuestionOptions(questionId));

                verifyNoInteractions(questionOptionRepository);
        }

        @Test
        void updateQuestionOption_shouldUpdateOptionDetails() {

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                when(questionOptionRepository.save(option))
                                .thenReturn(option);

                QuestionOption result = assessmentService.updateQuestionOption(
                                optionId, "implements", false, 2);

                assertEquals("implements", result.getOptionText());
                assertFalse(result.isCorrect());
                assertEquals(2, result.getDisplayOrder());

                verify(questionOptionRepository).save(option);
        }

        @Test
        void updateQuestionOption_shouldRejectPublishedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.PUBLISHED);

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.updateQuestionOption(
                                                optionId, "implements", false, 2));

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void updateQuestionOption_shouldRejectMissingOption() {

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionOptionNotFoundException.class,
                                () -> assessmentService.updateQuestionOption(
                                                optionId, "implements", false, 2));
        }

        @Test
        void updateQuestionOption_shouldRejectInvalidOrderWithoutChangingOption() {

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                assertThrows(
                                InvalidAssessmentInputException.class,
                                () -> assessmentService.updateQuestionOption(
                                                optionId, "implements", false, 0));

                assertEquals("extends", option.getOptionText());
                assertTrue(option.isCorrect());
                assertEquals(1, option.getDisplayOrder());

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void updateQuestionOption_shouldRejectInactiveParentQuestion() {

                question.setActive(false);

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.updateQuestionOption(
                                                optionId, "implements", false, 2));

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void softDeleteQuestionOption_shouldDeactivateOption() {

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                assessmentService.softDeleteQuestionOption(optionId);

                assertFalse(option.isActive());

                verify(questionOptionRepository).save(option);
        }

        @Test
        void softDeleteQuestionOption_shouldRejectClosedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.CLOSED);

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.softDeleteQuestionOption(optionId));

                assertTrue(option.isActive());

                verify(questionOptionRepository, never()).save(any());
        }

        @Test
        void softDeleteQuestionOption_shouldRejectMissingOption() {

                when(questionOptionRepository
                                .findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionOptionNotFoundException.class,
                                () -> assessmentService.softDeleteQuestionOption(optionId));
        }

        @Test
        void publishAssessment_shouldPublishValidDraftAssessment() {

                mockAssessmentForPublication();

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(3L);

                when(questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                questionId))
                                .thenReturn(1L);

                when(assessmentRepository.save(draftAssessment))
                                .thenReturn(draftAssessment);

                Assessment result = assessmentService.publishAssessment(assessmentId);

                assertSame(draftAssessment, result);
                assertEquals(
                                AssessmentStatus.PUBLISHED,
                                result.getStatus());

                assertTrue(result.isActive());

                verify(assessmentRepository).save(draftAssessment);
                verify(eventPublisher).publishEvent(new com.revature.p2.team.lms.enrollment.event.AssessmentPublished(
                                courseId, assessmentId, draftAssessment.getTitle()));
        }

        @Test
        void publishAssessment_shouldRejectPublishedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                verify(assessmentRepository, never()).save(any());

                verifyNoInteractions(
                                questionRepository,
                                questionOptionRepository);
        }

        @Test
        void publishAssessment_shouldRejectClosedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.CLOSED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                verify(assessmentRepository, never()).save(any());

                verifyNoInteractions(
                                questionRepository,
                                questionOptionRepository);
        }

        @Test
        void publishAssessment_shouldRejectMissingAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                verify(assessmentRepository, never()).save(any());

                verifyNoInteractions(
                                questionRepository,
                                questionOptionRepository);
        }

        @Test
        void publishAssessment_shouldRejectAssessmentWithoutQuestions() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of());

                assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
                verifyNoInteractions(questionOptionRepository);
        }

        @Test
        void publishAssessment_shouldRejectQuestionWithoutOptions() {

                mockAssessmentForPublication();

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(0L);

                var error = assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));
                assertEquals("Question 1 must contain at least two active answer options.", error.getMessage());

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void publishAssessment_shouldRejectQuestionWithOnlyOneOption() {

                mockAssessmentForPublication();

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(1L);

                assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void publishAssessment_shouldRejectQuestionWithoutCorrectOption() {

                mockAssessmentForPublication();

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(3L);

                when(questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                questionId))
                                .thenReturn(0L);

                var error = assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));
                assertEquals("Question 1 must contain exactly one correct answer.", error.getMessage());

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void publishAssessment_shouldRejectQuestionWithMultipleCorrectOptions() {

                mockAssessmentForPublication();

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(3L);

                when(questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                questionId))
                                .thenReturn(2L);

                assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void publishAssessment_shouldValidateEveryQuestion() {

                Long secondQuestionId = 4L;

                Question secondQuestion = new Question(
                                draftAssessment, "Second question", 2);

                ReflectionTestUtils.setField(
                                question, "id", questionId);

                ReflectionTestUtils.setField(
                                secondQuestion, "id", secondQuestionId);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of(question, secondQuestion));

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(3L);

                when(questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                questionId))
                                .thenReturn(1L);

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(secondQuestionId))
                                .thenReturn(1L);

                var error = assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));
                assertEquals("Question 2 must contain at least two active answer options.", error.getMessage());

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(questionOptionRepository)
                                .countByQuestion_IdAndActiveTrue(secondQuestionId);

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void publishAssessment_shouldPublishMultipleValidQuestions() {

                Long secondQuestionId = 4L;

                Question secondQuestion = new Question(
                                draftAssessment, "Second question", 2);

                ReflectionTestUtils.setField(
                                question, "id", questionId);

                ReflectionTestUtils.setField(
                                secondQuestion, "id", secondQuestionId);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of(question, secondQuestion));

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId))
                                .thenReturn(3L);

                when(questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                questionId))
                                .thenReturn(1L);

                when(questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(secondQuestionId))
                                .thenReturn(2L);

                when(questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                secondQuestionId))
                                .thenReturn(1L);

                when(assessmentRepository.save(draftAssessment))
                                .thenReturn(draftAssessment);

                Assessment result = assessmentService.publishAssessment(assessmentId);

                assertEquals(
                                AssessmentStatus.PUBLISHED,
                                result.getStatus());

                verify(assessmentRepository).save(draftAssessment);
        }

        @Test
        void publishAssessment_shouldRejectExcessiveTotalPoints() {

                question.setPoints(Integer.MAX_VALUE);

                Question secondQuestion = new Question(
                                draftAssessment, "Second question", 2);

                secondQuestion.setPoints(1);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of(question, secondQuestion));

                assertThrows(
                                InvalidAssessmentConfigurationException.class,
                                () -> assessmentService.publishAssessment(assessmentId));

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
                verifyNoInteractions(questionOptionRepository);
        }

        @Test
        void closeAssessment_shouldClosePublishedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.PUBLISHED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(assessmentRepository.save(draftAssessment))
                                .thenReturn(draftAssessment);

                Assessment result = assessmentService.closeAssessment(assessmentId);

                assertEquals(
                                AssessmentStatus.CLOSED,
                                result.getStatus());

                assertTrue(result.isActive());

                verify(assessmentRepository).save(draftAssessment);
        }

        @Test
        void closeAssessment_shouldRejectDraftAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.closeAssessment(assessmentId));

                assertEquals(
                                AssessmentStatus.DRAFT,
                                draftAssessment.getStatus());

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void closeAssessment_shouldRejectAlreadyClosedAssessment() {

                draftAssessment.setStatus(AssessmentStatus.CLOSED);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                assertThrows(
                                InvalidAssessmentStateException.class,
                                () -> assessmentService.closeAssessment(assessmentId));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void closeAssessment_shouldRejectMissingAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.closeAssessment(assessmentId));

                verify(assessmentRepository, never()).save(any());
        }

        @Test
        void getTrainerAssessmentDetails_shouldReturnQuestionsAndOptions() {

                ReflectionTestUtils.setField(
                                draftAssessment, "id", assessmentId);

                ReflectionTestUtils.setField(
                                question, "id", questionId);

                ReflectionTestUtils.setField(
                                option, "id", optionId);

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of(question));

                when(questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                questionId))
                                .thenReturn(List.of(option));

                TrainerAssessmentDetailResponse result = assessmentService.getTrainerAssessmentDetails(
                                assessmentId);

                assertEquals(assessmentId, result.assessment().id());
                assertEquals(1, result.questions().size());

                var questionDetail = result.questions().getFirst();

                assertEquals(questionId, questionDetail.question().id());
                assertEquals(1, questionDetail.options().size());

                assertEquals(
                                optionId,
                                questionDetail.options().getFirst().id());

                assertTrue(
                                questionDetail.options().getFirst().correct());
        }

        @Test
        void getTrainerAssessmentDetails_shouldSupportEmptyDraft() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.of(draftAssessment));

                when(questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId))
                                .thenReturn(List.of());

                TrainerAssessmentDetailResponse result = assessmentService.getTrainerAssessmentDetails(
                                assessmentId);

                assertTrue(result.questions().isEmpty());

                verifyNoInteractions(questionOptionRepository);
        }

        @Test
        void getTrainerAssessmentDetails_shouldRejectMissingAssessment() {

                when(assessmentRepository
                                .findByIdAndActiveTrue(assessmentId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.getTrainerAssessmentDetails(
                                                assessmentId));

                verifyNoInteractions(
                                questionRepository,
                                questionOptionRepository);
        }

        @Test
        void getCourseIdForQuestion_shouldReturnParentCourseId() {

                when(questionRepository.findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                Long result = assessmentService.getCourseIdForQuestion(questionId);

                assertEquals(courseId, result);
        }

        @Test
        void getCourseIdForQuestion_shouldRejectMissingQuestion() {

                when(questionRepository.findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.getCourseIdForQuestion(questionId));
        }

        @Test
        void getCourseIdForQuestion_shouldRejectInactiveAssessment() {

                draftAssessment.setActive(false);

                when(questionRepository.findByIdAndActiveTrue(questionId))
                                .thenReturn(Optional.of(question));

                assertThrows(
                                AssessmentNotFoundException.class,
                                () -> assessmentService.getCourseIdForQuestion(questionId));
        }

        @Test
        void getCourseIdForOption_shouldReturnParentCourseId() {

                when(questionOptionRepository.findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                Long result = assessmentService.getCourseIdForOption(optionId);

                assertEquals(courseId, result);
        }

        @Test
        void getCourseIdForOption_shouldRejectMissingOption() {

                when(questionOptionRepository.findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                QuestionOptionNotFoundException.class,
                                () -> assessmentService.getCourseIdForOption(optionId));
        }

        @Test
        void getCourseIdForOption_shouldRejectInactiveQuestion() {

                question.setActive(false);

                when(questionOptionRepository.findByIdAndActiveTrue(optionId))
                                .thenReturn(Optional.of(option));

                assertThrows(
                                QuestionNotFoundException.class,
                                () -> assessmentService.getCourseIdForOption(optionId));
        }
        @Test
        void resultDiscoveryQueriesPublishedAndClosedOnly() {
                var statuses = List.of(AssessmentStatus.PUBLISHED, AssessmentStatus.CLOSED);
                when(assessmentRepository.findByStatusInAndActiveTrueOrderByCourseIdAscIdAsc(statuses))
                                .thenReturn(List.of(draftAssessment));
                assertEquals(List.of(draftAssessment), assessmentService.getResultAssessments());
                verify(assessmentRepository).findByStatusInAndActiveTrueOrderByCourseIdAscIdAsc(statuses);
        }
}
