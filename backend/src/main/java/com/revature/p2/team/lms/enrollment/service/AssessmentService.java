package com.revature.p2.team.lms.enrollment.service;

import com.revature.p2.team.lms.enrollment.model.Assessment;
import com.revature.p2.team.lms.enrollment.model.Question;
import com.revature.p2.team.lms.enrollment.model.QuestionOption;

import com.revature.p2.team.lms.enrollment.dto.AssessmentResponse;
import com.revature.p2.team.lms.enrollment.dto.QuestionResponse;
import com.revature.p2.team.lms.enrollment.dto.QuestionOptionResponse;
import com.revature.p2.team.lms.enrollment.dto.TrainerAssessmentDetailResponse;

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

import com.revature.p2.team.lms.enrollment.event.AssessmentPublished;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AssessmentService {

        private final AssessmentRepository assessmentRepository;
        private final QuestionRepository questionRepository;
        private final QuestionOptionRepository questionOptionRepository;
        private final ApplicationEventPublisher eventPublisher;

        public AssessmentService(
                        AssessmentRepository assessmentRepository,
                        QuestionRepository questionRepository,
                        QuestionOptionRepository questionOptionRepository,
                        ApplicationEventPublisher eventPublisher) {

                this.assessmentRepository = assessmentRepository;
                this.questionRepository = questionRepository;
                this.questionOptionRepository = questionOptionRepository;
                this.eventPublisher = eventPublisher;
        }

        @Transactional
        public Assessment createAssessment(
                        Long courseId,
                        String title,
                        String description,
                        int passingPercentage) {

                if (courseId == null || courseId <= 0) {
                        throw new InvalidAssessmentInputException(
                                        "A valid course ID is required.");
                }

                validateAssessmentDetails(title, passingPercentage);

                Assessment assessment = new Assessment(courseId, title.trim());

                assessment.setDescription(description);
                assessment.setPassingPercentage(passingPercentage);

                return assessmentRepository.save(assessment);
        }

        @Transactional(readOnly = true)
        public Assessment getAssessment(Long assessmentId) {

                return assessmentRepository
                                .findByIdAndActiveTrue(assessmentId)
                                .orElseThrow(() -> new AssessmentNotFoundException(
                                                "Assessment not found: " + assessmentId));
        }

        @Transactional(readOnly = true)
        public List<Assessment> getCourseAssessments(Long courseId) {

                return assessmentRepository
                                .findByCourseIdAndActiveTrue(courseId);
        }

        @Transactional(readOnly = true)
        public List<Assessment> getPublishedAssessments(Long courseId) {

                return assessmentRepository
                                .findByCourseIdAndStatusAndActiveTrue(
                                                courseId,
                                                AssessmentStatus.PUBLISHED);
        }

        @Transactional(readOnly = true)
        public List<Assessment> getResultAssessments() {
                return assessmentRepository.findByStatusInAndActiveTrueOrderByCourseIdAscIdAsc(
                                List.of(AssessmentStatus.PUBLISHED, AssessmentStatus.CLOSED));
        }

        @Transactional
        public Assessment updateAssessment(
                        Long assessmentId,
                        String title,
                        String description,
                        int passingPercentage) {

                Assessment assessment = getAssessment(assessmentId);

                requireDraftAssessment(assessment);

                validateAssessmentDetails(title, passingPercentage);

                assessment.setTitle(title.trim());
                assessment.setDescription(description);
                assessment.setPassingPercentage(passingPercentage);

                return assessmentRepository.save(assessment);
        }

        @Transactional
        public void softDeleteAssessment(Long assessmentId) {

                Assessment assessment = getAssessment(assessmentId);

                requireDraftAssessment(assessment);

                assessment.setActive(false);

                assessmentRepository.save(assessment);
        }

        // Assessment content is editable only during the draft stage.
        private void requireDraftAssessment(Assessment assessment) {

                if (assessment.getStatus() != AssessmentStatus.DRAFT) {

                        throw new InvalidAssessmentStateException(
                                        "Only draft assessments can be modified.");
                }
        }

        private void validateAssessmentDetails(
                        String title,
                        int passingPercentage) {

                if (title == null || title.isBlank()) {
                        throw new InvalidAssessmentInputException(
                                        "Assessment title is required.");
                }

                if (title.trim().length() > 255) {
                        throw new InvalidAssessmentInputException(
                                        "Assessment title cannot exceed 255 characters.");
                }

                if (passingPercentage < 0 || passingPercentage > 100) {
                        throw new InvalidAssessmentInputException(
                                        "Passing percentage must be between 0 and 100.");
                }
        }

        private Question requireActiveQuestion(Long questionId) {

                Question question = questionRepository
                                .findByIdAndActiveTrue(questionId)
                                .orElseThrow(() -> new QuestionNotFoundException(
                                                "Question not found: " + questionId));

                // A question can still be marked active after its parent assessment is soft-deleted.
                if (!question.getAssessment().isActive()) {
                        throw new AssessmentNotFoundException(
                                        "Parent assessment is inactive.");
                }

                return question;
        }

        private QuestionOption requireActiveOption(Long optionId) {

                QuestionOption option = questionOptionRepository
                                .findByIdAndActiveTrue(optionId)
                                .orElseThrow(() -> new QuestionOptionNotFoundException(
                                                "Question option not found: " + optionId));

                // An option is available only while both its question and assessment are active.
                if (!option.getQuestion().isActive()) {
                        throw new QuestionNotFoundException(
                                        "Parent question is inactive.");
                }

                if (!option.getQuestion().getAssessment().isActive()) {
                        throw new AssessmentNotFoundException(
                                        "Parent assessment is inactive.");
                }

                return option;
        }

        private void validateQuestionDetails(
                        String questionText,
                        int points,
                        int displayOrder) {

                if (questionText == null || questionText.isBlank()) {
                        throw new InvalidAssessmentInputException(
                                        "Question text is required.");
                }

                if (points <= 0) {
                        throw new InvalidAssessmentInputException(
                                        "Question points must be greater than zero.");
                }

                if (displayOrder <= 0) {
                        throw new InvalidAssessmentInputException(
                                        "Display order must be greater than zero.");
                }
        }

        private void validateOptionDetails(
                        String optionText,
                        int displayOrder) {

                if (optionText == null || optionText.isBlank()) {
                        throw new InvalidAssessmentInputException(
                                        "Option text is required.");
                }

                if (displayOrder <= 0) {
                        throw new InvalidAssessmentInputException(
                                        "Display order must be greater than zero.");
                }
        }

        @Transactional
        public Question addQuestion(
                        Long assessmentId,
                        String questionText,
                        int points,
                        int displayOrder) {

                Assessment assessment = getAssessment(assessmentId);

                requireDraftAssessment(assessment);

                validateQuestionDetails(
                                questionText, points, displayOrder);

                Question question = new Question(
                                assessment,
                                questionText.trim(),
                                displayOrder);

                question.setPoints(points);

                return questionRepository.save(question);
        }

        @Transactional(readOnly = true)
        public List<Question> getQuestions(Long assessmentId) {

                getAssessment(assessmentId);

                return questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId);
        }

        @Transactional
        public Question updateQuestion(
                        Long questionId,
                        String questionText,
                        int points,
                        int displayOrder) {

                Question question = requireActiveQuestion(questionId);

                requireDraftAssessment(question.getAssessment());

                validateQuestionDetails(
                                questionText, points, displayOrder);

                question.setQuestionText(questionText.trim());
                question.setPoints(points);
                question.setDisplayOrder(displayOrder);

                return questionRepository.save(question);
        }

        @Transactional
        public void softDeleteQuestion(Long questionId) {

                Question question = requireActiveQuestion(questionId);

                requireDraftAssessment(question.getAssessment());

                List<QuestionOption> options = questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                questionId);

                // Deactivate the options and question together in the same transaction.
                options.forEach(option -> option.setActive(false));

                questionOptionRepository.saveAll(options);

                question.setActive(false);

                questionRepository.save(question);
        }

        @Transactional
        public QuestionOption addQuestionOption(
                        Long questionId,
                        String optionText,
                        boolean correct,
                        int displayOrder) {

                Question question = requireActiveQuestion(questionId);

                requireDraftAssessment(question.getAssessment());

                validateOptionDetails(optionText, displayOrder);

                requireNoOtherCorrectOption(questionId, null, correct);

                QuestionOption option = new QuestionOption(
                                question,
                                optionText.trim(),
                                correct,
                                displayOrder);

                return questionOptionRepository.save(option);
        }

        @Transactional(readOnly = true)
        public List<QuestionOption> getQuestionOptions(Long questionId) {

                requireActiveQuestion(questionId);

                return questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                questionId);
        }

        @Transactional
        public QuestionOption updateQuestionOption(
                        Long optionId,
                        String optionText,
                        boolean correct,
                        int displayOrder) {

                QuestionOption option = requireActiveOption(optionId);

                requireDraftAssessment(
                                option.getQuestion().getAssessment());

                validateOptionDetails(optionText, displayOrder);

                requireNoOtherCorrectOption(option.getQuestion().getId(), optionId, correct);

                option.setOptionText(optionText.trim());
                option.setCorrect(correct);
                option.setDisplayOrder(displayOrder);

                return questionOptionRepository.save(option);
        }

        private void requireNoOtherCorrectOption(Long questionId, Long editedOptionId, boolean correct) {
                if (correct && questionOptionRepository
                                .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(questionId)
                                .stream().anyMatch(existing -> existing.isCorrect()
                                                && (editedOptionId == null || !editedOptionId.equals(existing.getId())))) {
                        throw new InvalidAssessmentConfigurationException(
                                        "A question can have only one correct answer. Unmark the existing correct answer first.");
                }
        }

        @Transactional
        public void softDeleteQuestionOption(Long optionId) {

                QuestionOption option = requireActiveOption(optionId);

                requireDraftAssessment(
                                option.getQuestion().getAssessment());

                option.setActive(false);

                questionOptionRepository.save(option);
        }

        @Transactional
        public Assessment publishAssessment(Long assessmentId) {

                Assessment assessment = getAssessment(assessmentId);

                requireDraftAssessment(assessment);

                validateAssessmentForPublication(assessmentId);

                assessment.setStatus(AssessmentStatus.PUBLISHED);

                Assessment saved = assessmentRepository.save(assessment);
                eventPublisher.publishEvent(new AssessmentPublished(saved.getCourseId(), saved.getId(), saved.getTitle()));
                return saved;
        }

        @Transactional
        public Assessment closeAssessment(Long assessmentId) {

                Assessment assessment = getAssessment(assessmentId);

                if (assessment.getStatus() != AssessmentStatus.PUBLISHED) {

                        throw new InvalidAssessmentStateException(
                                        "Only published assessments can be closed.");
                }

                assessment.setStatus(AssessmentStatus.CLOSED);

                return assessmentRepository.save(assessment);
        }

        @Transactional(readOnly = true)
        public Long getCourseIdForQuestion(Long questionId) {

                Question question = requireActiveQuestion(questionId);

                return question.getAssessment().getCourseId();
        }

        @Transactional(readOnly = true)
        public Long getCourseIdForOption(Long optionId) {

                QuestionOption option = requireActiveOption(optionId);

                return option.getQuestion()
                                .getAssessment()
                                .getCourseId();
        }

        private void validateAssessmentForPublication(
                        Long assessmentId) {

                List<Question> questions = questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId);

                if (questions.isEmpty()) {

                        throw new InvalidAssessmentConfigurationException(
                                        "Assessment must contain at least one active question.");
                }

                // Sum into a long before checking whether the total fits in the attempt score fields.
                long totalPoints = questions.stream()
                                .mapToLong(Question::getPoints)
                                .sum();

                if (totalPoints > Integer.MAX_VALUE) {

                        throw new InvalidAssessmentConfigurationException(
                                        "Assessment total points exceed the supported maximum.");
                }

                for (int index = 0; index < questions.size(); index++) {

                        validateQuestionForPublication(questions.get(index), index + 1);
                }
        }

        private void validateQuestionForPublication(Question question, int questionNumber) {

                Long questionId = question.getId();

                long optionCount = questionOptionRepository
                                .countByQuestion_IdAndActiveTrue(questionId);

                if (optionCount < 2) {

                        throw new InvalidAssessmentConfigurationException(
                                        "Question " + questionNumber
                                                        + " must contain at least two active answer options.");
                }

                // Each question needs exactly one active correct option for single-choice grading.
                long correctOptionCount = questionOptionRepository
                                .countByQuestion_IdAndIsCorrectTrueAndActiveTrue(
                                                questionId);

                if (correctOptionCount != 1) {

                        throw new InvalidAssessmentConfigurationException(
                                        "Question " + questionNumber
                                                        + " must contain exactly one correct answer.");
                }
        }

        @Transactional(readOnly = true)
        public TrainerAssessmentDetailResponse getTrainerAssessmentDetails(
                        Long assessmentId) {

                Assessment assessment = getAssessment(assessmentId);

                List<Question> questions = questionRepository
                                .findByAssessment_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                assessmentId);

                // Trainer detail includes the correctness flags needed to review the answer key.
                var questionDetails = questions.stream()
                                .map(question -> {

                                        List<QuestionOptionResponse> options = questionOptionRepository
                                                        .findByQuestion_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(
                                                                        question.getId())
                                                        .stream()
                                                        .map(QuestionOptionResponse::from)
                                                        .toList();

                                        return new TrainerAssessmentDetailResponse.TrainerQuestionDetail(
                                                        QuestionResponse.from(question),
                                                        options);
                                })
                                .toList();

                return new TrainerAssessmentDetailResponse(
                                AssessmentResponse.from(assessment),
                                questionDetails);
        }
}
