package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class EnrollmentSagaIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final Set<UUID> replyIds = new HashSet<>();
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired EnrollmentSagaService service;
    @Autowired EnrollmentSagaRepository sagas;
    @Autowired EnrollmentRepository enrollments;
    @Autowired OutboxRepository outbox;
    @Autowired CourseReplyProcessor processor;
    @Autowired ProcessedEventRepository processed;
    @Autowired JdbcTemplate jdbc;

    @Test
    void requestQueuesBothContractEventsAndValidationConfirmsExactlyOnce() {
        var response = service.request(learner, course, "request-trace");
        UUID id = response.enrollmentId();
        var saga = sagas.findByEnrollmentId(id).orElseThrow();
        assertThat(response.status()).isEqualTo(EnrollmentStatus.PENDING);
        assertThat(response.decidedAt()).isNull();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.VALIDATING);
        assertThat(saga.getStep()).isEqualTo("VALIDATE_COURSE");
        assertThat(saga.getCreatedBy()).isEqualTo(learner.toString());
        assertThat(events(id)).extracting(OutboxEvent::getEventType)
                .containsExactlyInAnyOrder("EnrollmentRequested", "ValidateCourse");

        var request = event(id, "EnrollmentRequested");
        var command = event(id, "ValidateCourse");
        assertThat(request.getMessageKey()).isEqualTo(learner);
        assertThat(command.getMessageKey()).isEqualTo(id);
        assertThat(command.getTopic()).isEqualTo("lms.saga.enrollment.commands");
        var envelope = json.readTree(command.getPayload());
        assertThat(envelope.path("traceId").asText()).isEqualTo("request-trace");
        assertThat(envelope.path("payload").path("sagaId").asText()).isEqualTo(saga.getId().toString());
        assertThat(envelope.path("payload").path("enrollmentId").asText()).isEqualTo(id.toString());
        assertThat(envelope.path("payload").path("courseId").asText()).isEqualTo(course.toString());
        assertThat(envelope.path("payload").path("learnerId").asText()).isEqualTo(learner.toString());

        var validated = reply(saga.getId(), id, course, MessagingEventType.COURSE_VALIDATED, null);
        processor.process(validated, service);
        processor.process(validated, service);
        // A different event ID for the same (now terminal) saga must not mutate it again.
        processor.process(reply(saga.getId(), id, course, MessagingEventType.COURSE_REJECTED, "late"), service);
        assertThat(service.get(id, learner, false).status()).isEqualTo(EnrollmentStatus.CONFIRMED);
        assertThat(service.get(id, UUID.randomUUID(), true).decidedAt()).isNotNull();
        assertThat(sagas.findById(saga.getId()).orElseThrow().getStatus()).isEqualTo(SagaStatus.COMPLETED);
        assertThat(events(id)).extracting(OutboxEvent::getEventType)
                .containsExactlyInAnyOrder("EnrollmentRequested", "ValidateCourse", "EnrollmentConfirmed");
        var confirmed = event(id, "EnrollmentConfirmed");
        assertThat(confirmed.getMessageKey()).isEqualTo(learner);
        assertThat(json.readTree(confirmed.getPayload()).path("traceId").asText()).isEqualTo("reply-trace");
        assertThat(service.history(learner)).extracting(EnrollmentResponse::enrollmentId).containsExactly(id);
        assertThatThrownBy(() -> service.request(learner, course, "duplicate"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("DUPLICATE_ENROLLMENT"));
    }

    @Test
    void rejectionCompensatesAndReleasesLiveSlotForNewRequest() {
        UUID id = service.request(learner, course, "trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(id).orElseThrow();
        var reply = reply(saga.getId(), id, course, MessagingEventType.COURSE_REJECTED, "COURSE_NOT_PUBLISHED");
        processor.process(reply, service);
        processor.process(reply, service);
        processor.process(reply(saga.getId(), id, course, MessagingEventType.COURSE_VALIDATED, null), service);

        var result = service.get(id, learner, false);
        assertThat(result.status()).isEqualTo(EnrollmentStatus.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo("COURSE_NOT_PUBLISHED");
        assertThat(sagas.findById(saga.getId()).orElseThrow().getStatus()).isEqualTo(SagaStatus.COMPENSATED);
        assertThat(events(id)).extracting(OutboxEvent::getEventType)
                .containsExactlyInAnyOrder("EnrollmentRequested", "ValidateCourse", "EnrollmentRejected");
        assertThat(json.readTree(event(id, "EnrollmentRejected").getPayload())
                .path("payload").path("reason").asText()).isEqualTo("COURSE_NOT_PUBLISHED");
        assertThat(service.request(learner, course, "retry").enrollmentId()).isNotEqualTo(id);
    }

    @Test
    void invalidRepliesRollBackClaimAndDoNotChangeEnrollment() {
        UUID id = service.request(learner, course, "trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(id).orElseThrow();
        List<CourseValidationReply> invalid = List.of(
                reply(UUID.randomUUID(), id, course, MessagingEventType.COURSE_VALIDATED, null),
                reply(saga.getId(), UUID.randomUUID(), course, MessagingEventType.COURSE_VALIDATED, null),
                reply(saga.getId(), id, UUID.randomUUID(), MessagingEventType.COURSE_VALIDATED, null),
                reply(saga.getId(), id, course, MessagingEventType.COURSE_REJECTED, null),
                reply(saga.getId(), id, course, MessagingEventType.COURSE_REJECTED, " "),
                reply(saga.getId(), id, course, MessagingEventType.COURSE_REJECTED, "x".repeat(256)),
                reply(saga.getId(), id, course, MessagingEventType.VALIDATE_COURSE, null));
        for (var bad : invalid) {
            assertThatThrownBy(() -> processor.process(bad, service)).isInstanceOf(InvalidMessagingEventException.class);
            assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME, bad.eventId())).isEmpty();
        }
        assertThat(service.get(id, learner, false).status()).isEqualTo(EnrollmentStatus.PENDING);
        assertThat(events(id)).hasSize(2);
        assertThatThrownBy(() -> service.handle(invalid.getFirst())).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void concurrentRequestsLeaveOneEnrollmentOneSagaAndTwoEvents() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2), go = new CountDownLatch(1);
            Callable<Object> task = () -> {
                ready.countDown();
                if (!go.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("start timeout");
                try {
                    return service.request(learner, course, "race");
                } catch (ApiException e) {
                    return e.getCode();
                }
            };
            Future<Object> a = executor.submit(task), b = executor.submit(task);
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<Object> results = List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
            assertThat(results).contains("DUPLICATE_ENROLLMENT");
            assertThat(results.stream().filter(EnrollmentResponse.class::isInstance)).hasSize(1);
            var rows = enrollments.findByLearnerIdOrderByRequestedAtDesc(learner);
            assertThat(rows).hasSize(1);
            UUID id = rows.getFirst().getId();
            assertThat(sagas.findByEnrollmentId(id)).isPresent();
            assertThat(events(id)).hasSize(2);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void outboxFailureRollsBackRequestAndSaga() {
        assertThatThrownBy(() -> service.request(learner, course, null)).isInstanceOf(NullPointerException.class);
        assertThat(enrollments.findByLearnerIdOrderByRequestedAtDesc(learner)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM saga_state WHERE created_by = ?", Long.class,
                learner.toString())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM outbox WHERE created_by = ?", Long.class,
                learner.toString())).isZero();
    }

    private CourseValidationReply reply(UUID saga, UUID enrollment, UUID replyCourse,
                                         MessagingEventType type, String reason) {
        UUID eventId = UUID.randomUUID();
        replyIds.add(eventId);
        return new CourseValidationReply(eventId, type, Instant.now(), "reply-trace", saga, enrollment, replyCourse, reason);
    }

    private List<OutboxEvent> events(UUID enrollmentId) {
        return outbox.findAll().stream().filter(e -> e.getAggregateId().equals(enrollmentId)).toList();
    }

    private OutboxEvent event(UUID enrollmentId, String type) {
        return events(enrollmentId).stream().filter(e -> e.getEventType().equals(type)).findFirst().orElseThrow();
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
