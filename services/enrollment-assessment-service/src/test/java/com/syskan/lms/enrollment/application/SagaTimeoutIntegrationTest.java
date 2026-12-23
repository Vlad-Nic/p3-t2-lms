package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class SagaTimeoutIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final List<UUID> replyIds = new ArrayList<>();
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired EnrollmentSagaService service;
    @Autowired EnrollmentSagaRepository sagas;
    @Autowired OutboxRepository outbox;
    @Autowired CourseReplyProcessor processor;
    @Autowired ProcessedEventRepository processed;
    @Autowired JdbcTemplate jdbc;

    @Test
    void persistedDeadlineUsesDefaultAndWorkerOnlyExpiresDueSagas() {
        var response = service.request(learner, course, "original-trace");
        UUID enrollment = response.enrollmentId();
        var saga = sagas.findByEnrollmentId(enrollment).orElseThrow();
        assertThat(saga.getDeadlineAt()).isEqualTo(response.requestedAt().plusSeconds(30));
        assertThat(saga.getTraceId()).isEqualTo("original-trace");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '5' AND success = 1",
                Integer.class)).isEqualTo(1);

        // Explicit expiration and scan must not change an unexpired request.
        freshDeadline(saga.getId());
        service.expire(UUID.randomUUID());
        service.expire(saga.getId());
        var worker = new SagaTimeoutWorker(sagas, service, true, 20);
        worker.poll();
        assertThat(service.get(enrollment, learner, false).status()).isEqualTo(EnrollmentStatus.PENDING);
        assertThat(events(enrollment)).hasSize(2);

        makeDue(saga.getId());
        worker.poll();
        worker.poll();
        service.expire(saga.getId());
        assertTimedOut(enrollment, saga.getId());
        assertThat(service.request(learner, course, "retry").enrollmentId()).isNotEqualTo(enrollment);
    }

    @Test
    void lateReplyBeforeWorkerEnforcesDeadlineAndDuplicatesAreIgnored() {
        UUID enrollment = service.request(learner, course, "original-trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(enrollment).orElseThrow();
        makeDue(saga.getId());
        var late = reply(saga.getId(), enrollment, MessagingEventType.COURSE_VALIDATED, null);
        processor.process(late, service);
        processor.process(late, service);
        var later = reply(saga.getId(), enrollment, MessagingEventType.COURSE_REJECTED, "COURSE_NOT_PUBLISHED");
        processor.process(later, service);
        service.expire(saga.getId());
        assertTimedOut(enrollment, saga.getId());
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME,
                late.eventId())).isPresent();
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME,
                later.eventId())).isPresent();
    }

    @Test
    void completedAndCompensatedSagasCannotBeTimedOutEvenWhenDeadlinePassed() {
        UUID enrollment = service.request(learner, course, "original-trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(enrollment).orElseThrow();
        freshDeadline(saga.getId());
        processor.process(reply(saga.getId(), enrollment, MessagingEventType.COURSE_VALIDATED, null), service);
        makeDue(saga.getId());
        service.expire(saga.getId());
        assertThat(service.get(enrollment, learner, false).status()).isEqualTo(EnrollmentStatus.CONFIRMED);
        assertThat(events(enrollment)).extracting(OutboxEvent::getEventType)
                .containsExactlyInAnyOrder("EnrollmentRequested", "ValidateCourse", "EnrollmentConfirmed");

        UUID otherCourse = UUID.randomUUID();
        UUID rejected = service.request(learner, otherCourse, "original-trace").enrollmentId();
        var compensated = sagas.findByEnrollmentId(rejected).orElseThrow();
        freshDeadline(compensated.getId());
        var rejection = new CourseValidationReply(UUID.randomUUID(), MessagingEventType.COURSE_REJECTED,
                Instant.now(), "reply-trace", compensated.getId(), rejected, otherCourse, "COURSE_NOT_PUBLISHED");
        replyIds.add(rejection.eventId());
        processor.process(rejection, service);
        makeDue(compensated.getId());
        service.expire(compensated.getId());
        assertThat(service.get(rejected, learner, false).rejectionReason()).isEqualTo("COURSE_NOT_PUBLISHED");
        assertThat(sagas.findById(compensated.getId()).orElseThrow().getStatus()).isEqualTo(SagaStatus.COMPENSATED);
        assertThat(events(rejected)).hasSize(3);
    }

    @Test
    void concurrentTimeoutWorkersAndLateReplyProduceOneOutcome() throws Exception {
        UUID enrollment = service.request(learner, course, "original-trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(enrollment).orElseThrow();
        makeDue(saga.getId());
        var late = reply(saga.getId(), enrollment, MessagingEventType.COURSE_VALIDATED, null);

        race(() -> service.expire(saga.getId()), () -> service.expire(saga.getId()),
                () -> processor.process(late, service));
        assertTimedOut(enrollment, saga.getId());
    }

    @Test
    void rollbackOfTimeoutDecisionLeavesSagaEligibleForRecovery() {
        UUID enrollment = service.request(learner, course, "original-trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(enrollment).orElseThrow();
        makeDue(saga.getId());
        var late = reply(saga.getId(), enrollment, MessagingEventType.COURSE_VALIDATED, null);
        // Exercise the exact timeout branch inside the reply transaction, then force rollback.
        assertThatThrownBy(() -> processor.process(late, event -> {
            service.handle(event);
            throw new IllegalStateException("simulated failure before commit");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(service.get(enrollment, learner, false).status()).isEqualTo(EnrollmentStatus.PENDING);
        assertThat(sagas.findById(saga.getId()).orElseThrow().getStatus()).isEqualTo(SagaStatus.VALIDATING);
        assertThat(events(enrollment)).hasSize(2);
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME,
                late.eventId())).isEmpty();
        service.expire(saga.getId());
        assertTimedOut(enrollment, saga.getId());
    }

    private void assertTimedOut(UUID enrollment, UUID saga) {
        var result = service.get(enrollment, learner, false);
        assertThat(result.status()).isEqualTo(EnrollmentStatus.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo("VALIDATION_TIMEOUT");
        assertThat(result.decidedAt()).isNotNull();
        assertThat(sagas.findById(saga).orElseThrow().getStatus()).isEqualTo(SagaStatus.FAILED);
        assertThat(events(enrollment)).extracting(OutboxEvent::getEventType)
                .containsExactlyInAnyOrder("EnrollmentRequested", "ValidateCourse", "EnrollmentRejected");
        var event = events(enrollment).stream().filter(e -> e.getEventType().equals("EnrollmentRejected"))
                .findFirst().orElseThrow();
        assertThat(event.getMessageKey()).isEqualTo(learner);
        var envelope = json.readTree(event.getPayload());
        assertThat(envelope.path("traceId").asText()).isEqualTo("original-trace");
        assertThat(envelope.path("payload").path("reason").asText()).isEqualTo("VALIDATION_TIMEOUT");
        assertThat(envelope.path("payload").path("enrollmentId").asText()).isEqualTo(enrollment.toString());
    }

    private void makeDue(UUID sagaId) {
        jdbc.update("UPDATE saga_state SET deadline_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 SECOND) WHERE id = ?",
                sagaId.toString());
    }

    private void freshDeadline(UUID sagaId) {
        jdbc.update("UPDATE saga_state SET deadline_at = DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 5 MINUTE) WHERE id = ?",
                sagaId.toString());
    }

    private List<OutboxEvent> events(UUID id) {
        return outbox.findAll().stream().filter(e -> e.getAggregateId().equals(id)).toList();
    }

    private CourseValidationReply reply(UUID saga, UUID enrollment, MessagingEventType type, String reason) {
        var reply = new CourseValidationReply(UUID.randomUUID(), type, Instant.now(), "reply-trace",
                saga, enrollment, course, reason);
        replyIds.add(reply.eventId());
        return reply;
    }

    private void race(Runnable... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (Runnable task : tasks) {
                futures.add(pool.submit(() -> {
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("start timeout");
                    task.run();
                    return null;
                }));
            }
            start.countDown();
            for (var future : futures) future.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    @AfterEach
    void cleanup() {
        for (UUID id : replyIds) {
            jdbc.update("DELETE FROM processed_events WHERE event_id = ?", id.toString());
        }
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM saga_state WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ?", learner.toString());
    }
}
