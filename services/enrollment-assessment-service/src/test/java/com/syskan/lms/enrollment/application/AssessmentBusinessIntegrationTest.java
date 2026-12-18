package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.*;

import static com.syskan.lms.enrollment.application.AssessmentProblem.Code.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class AssessmentBusinessIntegrationTest extends MySqlTestBase {

    private final UUID trainer = UUID.randomUUID(), learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final UUID yes = UUID.randomUUID(), no = UUID.randomUUID(), extra = UUID.randomUUID();

    @Autowired
    AssessmentService assessments;
    @Autowired
    QuestionService questions;
    @Autowired
    AssessmentSubmissionService submissions;
    @Autowired
    EnrollmentRepository enrollments;
    @Autowired
    QuestionRepository questionRepository;
    @Autowired
    AssessmentJson json;
    @Autowired
    EntityManager em;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void assessmentLifecycleAndSoftDeletion() {
        AssessmentResponse a = draft();
        assertThat(assessments.get(a.id()).title()).isEqualTo("Quiz");
        assertThat(assessments.list(course)).hasSize(1);
        AssessmentResponse updated = assessments.update(a.id(), new AssessmentRequest(" Updated ", "Description", 80));
        assertThat(updated.title()).isEqualTo("Updated");
        assertThat(updated.passingPercentage()).isEqualTo(80);
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        assertThat(questions.list(a.id())).hasSize(1);
        assertThat(questions.trainerDetail(a.id()).questions()).hasSize(1);
        TrainerQuestion edited = questions.update(q.id(), new QuestionRequest(2, "Updated?", QuestionType.SINGLE_CHOICE,
                3, options(), List.of(no)));
        assertThat(edited.position()).isEqualTo(2);
        assertThat(edited.correctAnswers()).containsExactly(no);
        questions.delete(q.id());
        assertThat(questions.list(a.id())).isEmpty();
        questions.add(a.id(), trainer, single());
        em.flush();
        em.clear();
        assertThat(assessments.publish(a.id()).status()).isEqualTo(AssessmentStatus.PUBLISHED);
        assertThat(assessments.close(a.id()).status()).isEqualTo(AssessmentStatus.CLOSED);
        AssessmentResponse deleted = draft();
        assessments.delete(deleted.id());
        assertThat(assessments.list(course)).hasSize(1);
        fails(NOT_FOUND, () -> assessments.get(deleted.id()));
    }

    @Test
    void learnerGetsNoCorrectAnswersAndCanSubmitAndReviewMultipleAttempts() {
        AssessmentResponse a = draft();
        TrainerQuestion single = questions.add(a.id(), trainer, single());
        TrainerQuestion multi = questions.add(a.id(), trainer,
                new QuestionRequest(2, "Multi", QuestionType.MULTI_CHOICE,
                        3, options(), List.of(yes, no)));
        TrainerQuestion tf = questions.add(a.id(), trainer, new QuestionRequest(3, "True?", QuestionType.TRUE_FALSE,
                1, List.of(new Option(yes, " True "), new Option(no, "False")), List.of(yes)));
        assessments.publish(a.id());
        Enrollment enrollment = enroll();
        em.flush();
        em.clear();
        draft(); // same course: the learner catalogue must filter out drafts
        assertThat(submissions.listPublished(course, learner)).extracting(AssessmentResponse::id)
                .containsExactly(a.id());
        LearnerDetail detail = submissions.learnerDetail(a.id(), learner);
        assertThat(detail.questions()).hasSize(3);
        assertThat(json.write(detail)).doesNotContain("correctAnswers");
        assertThat(detail.questions().getFirst().options()).hasSize(2);

        AttemptResponse pass = submissions.submit(a.id(), learner, submit(
                answer(single.id(), yes), answer(multi.id(), no, yes), answer(tf.id(), yes)));
        assertThat(pass.score()).isEqualTo(6);
        assertThat(pass.maxScore()).isEqualTo(6);
        assertThat(pass.passed()).isTrue();
        assertThat(pass.enrollmentId()).isEqualTo(enrollment.getId());
        assertThat(pass.answers().getFirst().selectedOptionTexts()).containsExactly("Yes");
        AttemptResponse fail = submissions.submit(a.id(), learner, submit(
                answer(single.id(), no), answer(multi.id(), yes), answer(tf.id(), no)));
        assertThat(fail.score()).isZero();
        assertThat(fail.passed()).isFalse();
        em.flush();
        em.clear();
        assertThat(submissions.history(learner)).extracting(AttemptResponse::id)
                .containsExactlyInAnyOrder(pass.id(), fail.id());
        assertThat(submissions.getAttempt(pass.id(), learner).answers()).hasSize(3);
        assertThat(submissions.results(a.id())).hasSize(2);
        fails(NOT_FOUND, () -> submissions.getAttempt(pass.id(), UUID.randomUUID()));
    }

    @Test
    void assessmentInputValidationAndMissingRecords() {
        fails(INVALID_INPUT, () -> assessments.create(null, trainer, valid()));
        fails(INVALID_INPUT, () -> assessments.create(course, null, valid()));
        fails(INVALID_INPUT, () -> assessments.create(course, trainer, null));
        fails(INVALID_INPUT, () -> assessments.create(course, trainer, new AssessmentRequest(null, null, 70)));
        fails(INVALID_INPUT, () -> assessments.create(course, trainer, new AssessmentRequest(" ", null, 70)));
        fails(INVALID_INPUT,
                () -> assessments.create(course, trainer, new AssessmentRequest("a".repeat(256), null, 70)));
        fails(INVALID_INPUT, () -> assessments.create(course, trainer, new AssessmentRequest("Quiz", null, -1)));
        fails(INVALID_INPUT, () -> assessments.create(course, trainer, new AssessmentRequest("Quiz", null, 101)));
        fails(NOT_FOUND, () -> assessments.get(UUID.randomUUID()));
        fails(NOT_FOUND, () -> questions.add(UUID.randomUUID(), trainer, single()));
        fails(NOT_FOUND, () -> questions.update(UUID.randomUUID(), single()));
        AssessmentResponse a = draft();
        fails(INVALID_INPUT, () -> questions.add(a.id(), null, single()));
        fails(INVALID_STATE, () -> assessments.close(a.id()));
        fails(INVALID_STATE, () -> submissions.results(a.id()));
    }

    @Test
    void publishedAssessmentCannotBeEditedAndClosedCannotBeSubmitted() {
        AssessmentResponse a = draft();
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        assessments.publish(a.id());
        enroll();
        fails(INVALID_STATE, () -> assessments.update(a.id(), valid()));
        fails(INVALID_STATE, () -> assessments.delete(a.id()));
        fails(INVALID_STATE, () -> assessments.publish(a.id()));
        fails(INVALID_STATE, () -> questions.add(a.id(), trainer, single()));
        fails(INVALID_STATE, () -> questions.update(q.id(), single()));
        fails(INVALID_STATE, () -> questions.delete(q.id()));
        assessments.close(a.id());
        fails(INVALID_STATE, () -> submissions.submit(a.id(), learner, submit(answer(q.id(), yes))));
    }

    @Test
    void publicationRejectsIncompleteAssessmentAndUnapprovedAiDraft() {
        AssessmentResponse a = draft();
        fails(INVALID_CONFIGURATION, () -> assessments.publish(a.id()));
        Question question = questionRepository.save(new Question(a.id(), 1, "AI?", QuestionType.SINGLE_CHOICE,
                json.write(options()), json.write(List.of(yes)), QuestionSource.AI_DRAFT, 1, trainer));
        fails(INVALID_CONFIGURATION, () -> assessments.publish(a.id()));
        questions.delete(question.getId());
        TrainerQuestion q = questions.add(a.id(), trainer, new QuestionRequest(1, "Draft", QuestionType.SINGLE_CHOICE,
                1, List.of(), List.of()));
        fails(INVALID_CONFIGURATION, () -> assessments.publish(a.id()));
        questions.update(q.id(),
                new QuestionRequest(1, "Ready", QuestionType.SINGLE_CHOICE, 1, options(), List.of(yes)));
        assertThat(assessments.publish(a.id()).status()).isEqualTo(AssessmentStatus.PUBLISHED);
    }

    @Test
    void learnerMustHaveEligibleEnrollmentAndAssessmentMustBePublished() {
        AssessmentResponse a = draft();
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        fails(INVALID_STATE, () -> submissions.learnerDetail(a.id(), learner));
        assessments.publish(a.id());
        enrollments.saveAndFlush(new Enrollment(learner, course, Instant.now()));
        fails(ENROLLMENT_REQUIRED, () -> submissions.learnerDetail(a.id(), learner));
        fails(ENROLLMENT_REQUIRED, () -> submissions.submit(a.id(), learner, submit(answer(q.id(), yes))));
    }

    @Test
    void malformedSubmissionsAreRejectedBeforeSaving() {
        AssessmentResponse a = draft();
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        assessments.publish(a.id());
        enroll();
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, null));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, new SubmissionRequest(null)));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, new SubmissionRequest(List.of())));
        fails(INVALID_INPUT,
                () -> submissions.submit(a.id(), learner, new SubmissionRequest(Collections.singletonList(null))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner,
                new SubmissionRequest(List.of(new AnswerSubmission(null, List.of(yes))))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner,
                new SubmissionRequest(List.of(new AnswerSubmission(q.id(), null)))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner,
                new SubmissionRequest(List.of(new AnswerSubmission(q.id(), Collections.singletonList(null))))));
        fails(INVALID_INPUT,
                () -> submissions.submit(a.id(), learner, submit(answer(q.id(), yes), answer(q.id(), no))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, submit(answer(UUID.randomUUID(), yes))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, submit(answer(q.id(), yes, yes))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, submit(answer(q.id()))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, submit(answer(q.id(), yes, no))));
        fails(INVALID_INPUT, () -> submissions.submit(a.id(), learner, submit(answer(q.id(), extra))));
        assertThat(submissions.history(learner)).isEmpty();
    }

    @Test
    void completedEnrollmentCannotSubmitNewAttemptsButKeepsReadAccess() {

        AssessmentResponse a = draft();
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        assessments.publish(a.id());

        Enrollment enrollment = enroll();

        AttemptResponse earlier = submissions.submit(a.id(), learner, submit(answer(q.id(), yes)));
        assertThat(earlier.passed()).isTrue();

        // Simulate course completion.
        em.flush();

        jdbc.update(
                "UPDATE enrollments SET status = 'COMPLETED' WHERE id = ?",
                enrollment.getId().toString());

        em.clear();

        assertThat(enrollments.findById(enrollment.getId()).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.COMPLETED);

        fails(ENROLLMENT_REQUIRED, () -> submissions.submit(a.id(), learner, submit(answer(q.id(), yes))));

        // Existing attempt is untouched and no new one was saved
        assertThat(submissions.history(learner)).extracting(AttemptResponse::id).containsExactly(earlier.id());
        assertThat(submissions.getAttempt(earlier.id(), learner).score()).isEqualTo(2);

        // Read access for completed learners is unchanged
        assertThat(submissions.learnerDetail(a.id(), learner).questions()).hasSize(1);
        assertThat(submissions.listPublished(course, learner)).hasSize(1);
    }

    @Test
    void rejectedEnrollmentCannotSubmit() {
        
        AssessmentResponse a = draft();
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        assessments.publish(a.id());

        Enrollment enrollment = new Enrollment(
                learner, course, Instant.now());

        enrollment.reject("COURSE_NOT_PUBLISHED", Instant.now());
        enrollments.saveAndFlush(enrollment);

        fails(ENROLLMENT_REQUIRED, () -> submissions.submit(
                a.id(), learner, submit(answer(q.id(), yes))));

        assertThat(submissions.history(learner)).isEmpty();
    }

    @Test
    void cancelledEnrollmentCannotSubmit() {

        AssessmentResponse a = draft();
        TrainerQuestion q = questions.add(a.id(), trainer, single());
        assessments.publish(a.id());

        Enrollment enrollment = enroll();

        em.flush();

        jdbc.update(
                "UPDATE enrollments SET status = 'CANCELLED' WHERE id = ?",
                enrollment.getId().toString());

        em.clear();

        fails(ENROLLMENT_REQUIRED, () -> submissions.submit(
                a.id(), learner, submit(answer(q.id(), yes))));

        assertThat(submissions.history(learner)).isEmpty();
    }

    private AssessmentRequest valid() {
        return new AssessmentRequest(" Quiz ", null, 70);
    }

    private AssessmentResponse draft() {
        return assessments.create(course, trainer, valid());
    }

    private List<Option> options() {
        return List.of(new Option(yes, "Yes"), new Option(no, "No"));
    }

    private QuestionRequest single() {
        return new QuestionRequest(1, "Question?", QuestionType.SINGLE_CHOICE, 2, options(), List.of(yes));
    }

    private Enrollment enroll() {
        Enrollment enrollment = new Enrollment(learner, course, Instant.now());
        enrollment.confirm(Instant.now());
        return enrollments.saveAndFlush(enrollment);
    }

    private static AnswerSubmission answer(UUID question, UUID... options) {
        return new AnswerSubmission(question, List.of(options));
    }

    private static SubmissionRequest submit(AnswerSubmission... answers) {
        return new SubmissionRequest(List.of(answers));
    }

    private static void fails(AssessmentProblem.Code code, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(AssessmentProblem.class,
                ex -> assertThat(ex.getCode()).isEqualTo(code));
    }
}
