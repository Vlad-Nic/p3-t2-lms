package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.AssessmentRepository;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import org.slf4j.MDC;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

/** No outer transaction: checks that each application-service transaction really commits. */
@SpringBootTest
class AssessmentCommitIntegrationTest extends MySqlTestBase {
    private final UUID course = UUID.randomUUID();
    private final UUID learner = UUID.randomUUID();
    private final UUID trainer = UUID.randomUUID();
    @Autowired AssessmentService assessments;
    @Autowired QuestionService questions;
    @Autowired AssessmentSubmissionService submissions;
    @Autowired AssessmentRepository assessmentRepository;
    @Autowired EnrollmentRepository enrollments;
    @Autowired JdbcTemplate jdbc;
    @Autowired OutboxRepository outbox;
    @Autowired PlatformTransactionManager transactions;

    @Test
    void questionEditIncrementsParentVersionAndSubmissionCommits() {
        AssessmentResponse a = assessments.create(course, trainer, new AssessmentRequest("Committed quiz", null, 100));
        long before = assessmentRepository.findById(a.id()).orElseThrow().getVersion();
        UUID yes = UUID.randomUUID(), no = UUID.randomUUID();
        TrainerQuestion q = questions.add(a.id(), trainer, new QuestionRequest(1, "Ready?", QuestionType.SINGLE_CHOICE,
                1, List.of(new Option(yes, "Yes"), new Option(no, "No")), List.of(yes)));
        long after = assessmentRepository.findById(a.id()).orElseThrow().getVersion();
        assertThat(after).isGreaterThan(before);
        assessments.publish(a.id());
        Enrollment e = new Enrollment(learner, course, Instant.now());
        e.confirm(Instant.now());
        enrollments.saveAndFlush(e);
        AttemptResponse attempt = submissions.submit(a.id(), learner,
                new SubmissionRequest(List.of(new AnswerSubmission(q.id(), List.of(yes)))));
        assertThat(attempt.passed()).isTrue();
        assertThat(submissions.getAttempt(attempt.id(), learner).score()).isEqualTo(1);
        assertGrade(attempt, a.id(), e.getId(), null);

        String trace = "4bf92f3577b34da6a3ce929d0e0e4736";
        try (var ignored = MDC.putCloseable("traceId", trace)) {
            AttemptResponse failed = submissions.submit(a.id(), learner,
                    new SubmissionRequest(List.of(new AnswerSubmission(q.id(), List.of(no)))));
            assertThat(failed.passed()).isFalse();
            assertGrade(failed, a.id(), e.getId(), trace);
        }
        assertThatThrownBy(() -> submissions.submit(a.id(), learner,
                new SubmissionRequest(List.of()))).isInstanceOf(AssessmentProblem.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM outbox WHERE created_by = ?", Long.class,
                learner.toString())).isEqualTo(2L);

        UUID rolledBack = new TransactionTemplate(transactions).execute(status -> {
            try (var ignored = MDC.putCloseable("traceId", " ")) {
                AttemptResponse result = submissions.submit(a.id(), learner,
                        new SubmissionRequest(List.of(new AnswerSubmission(q.id(), List.of(yes)))));
                status.setRollbackOnly();
                return result.id();
            }
        });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attempts WHERE id = ?", Long.class,
                rolledBack.toString())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM outbox WHERE aggregate_id = ?", Long.class,
                rolledBack.toString())).isZero();
    }

    private void assertGrade(AttemptResponse attempt, UUID assessmentId, UUID enrollmentId, String trace) {
        var matching = outbox.findAll().stream().filter(e -> e.getAggregateId().equals(attempt.id())).toList();
        assertThat(matching).hasSize(1);
        OutboxEvent event = matching.getFirst();
        assertThat(event.getEventType()).isEqualTo("AssessmentGraded");
        assertThat(event.getTopic()).isEqualTo("lms.assessment.events");
        assertThat(event.getMessageKey()).isEqualTo(learner);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        var envelope = JsonMapper.builder().build().readTree(event.getPayload());
        assertThat(envelope.path("eventId").asText()).isEqualTo(event.getId().toString());
        assertThat(envelope.path("schemaVersion").asInt()).isEqualTo(1);
        if (trace == null) {
            assertThat(envelope.path("traceId").asText()).matches("[0-9a-f]{32}");
        } else {
            assertThat(envelope.path("traceId").asText()).isEqualTo(trace);
        }
        var payload = envelope.path("payload");
        assertThat(payload.path("attemptId").asText()).isEqualTo(attempt.id().toString());
        assertThat(payload.path("assessmentId").asText()).isEqualTo(assessmentId.toString());
        assertThat(payload.path("enrollmentId").asText()).isEqualTo(enrollmentId.toString());
        assertThat(payload.path("learnerId").asText()).isEqualTo(learner.toString());
        assertThat(payload.path("courseId").asText()).isEqualTo(course.toString());
        assertThat(payload.path("score").asInt()).isEqualTo(attempt.score());
        assertThat(payload.path("maxScore").asInt()).isEqualTo(attempt.maxScore());
        assertThat(payload.path("passed").asBoolean()).isEqualTo(attempt.passed());
    }

    @AfterEach
    void removeCommittedFixtures() {
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM attempts WHERE learner_id = ?", learner.toString());
        jdbc.update("DELETE q FROM questions q JOIN assessments a ON q.assessment_id = a.id WHERE a.course_id = ?",
                course.toString());
        jdbc.update("DELETE FROM assessments WHERE course_id = ?", course.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ? AND course_id = ?", learner.toString(), course.toString());
    }
}
