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

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties = "lms.saga.validation-timeout-ms=300000")
class CourseLifecycleIntegrationTest extends MySqlTestBase {
    private final UUID course = UUID.randomUUID();
    private final Set<UUID> events = new HashSet<>();
    @Autowired CourseLifecycleProcessor processor;
    @Autowired EnrollmentSagaService service;
    @Autowired CourseReplyProcessor replies;
    @Autowired EnrollmentRepository enrollments;
    @Autowired EnrollmentSagaRepository sagas;
    @Autowired ProcessedEventRepository processed;
    @Autowired JdbcTemplate jdbc;

    @Test
    void archiveRejectsPendingAndFutureRequestsButPreservesConfirmedAndCompleted() {
        UUID learner = UUID.randomUUID();
        EnrollmentResponse pending = service.request(learner, course, "request");
        Enrollment confirmed = fixture(false), completed = fixture(true);
        var archive = notice("CourseArchived", "archive");
        processor.process(archive);
        processor.process(archive);
        processor.process(notice("CourseArchived", "duplicate-step"));
        processor.process(notice("CoursePublished", "late-publish"));

        assertThat(status(pending.enrollmentId())).isEqualTo(EnrollmentStatus.REJECTED);
        assertThat(enrollments.findById(pending.enrollmentId()).orElseThrow().getRejectionReason())
                .isEqualTo("COURSE_ARCHIVED");
        var saga = sagas.findByEnrollmentId(pending.enrollmentId()).orElseThrow();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
        assertThat(status(confirmed.getId())).isEqualTo(EnrollmentStatus.CONFIRMED);
        assertThat(status(completed.getId())).isEqualTo(EnrollmentStatus.COMPLETED);
        assertThat(claimed(archive)).isTrue();
        UUID replyId = UUID.randomUUID();
        events.add(replyId);
        replies.process(new CourseValidationReply(replyId, MessagingEventType.COURSE_VALIDATED, Instant.now(),
                "late", saga.getId(), pending.enrollmentId(), course, null), service);
        assertThat(status(pending.enrollmentId())).isEqualTo(EnrollmentStatus.REJECTED);
        assertThat(rejections(pending.enrollmentId())).isEqualTo(1L);
        assertThatThrownBy(() -> service.request(UUID.randomUUID(), course, "late"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo("COURSE_ARCHIVED"));
    }

    @Test
    void archiveHonorsAlreadyExpiredPendingSaga() {
        var pending = service.request(UUID.randomUUID(), course, "request");
        var saga = sagas.findByEnrollmentId(pending.enrollmentId()).orElseThrow();
        jdbc.update("UPDATE saga_state SET deadline_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND WHERE id = ?",
                saga.getId().toString());
        processor.process(notice("CourseArchived", "archive"));
        assertThat(status(pending.enrollmentId())).isEqualTo(EnrollmentStatus.REJECTED);
        assertThat(enrollments.findById(pending.enrollmentId()).orElseThrow().getRejectionReason())
                .isEqualTo("VALIDATION_TIMEOUT");
        assertThat(sagas.findById(saga.getId()).orElseThrow().getStatus()).isEqualTo(SagaStatus.FAILED);
    }

    @Test
    void rollbackDoesNotLeaveArchiveGateClaimOrRejection() {
        var pending = service.request(UUID.randomUUID(), course, "request");
        var broken = notice("CourseArchived", null);
        assertThatThrownBy(() -> processor.process(broken)).isInstanceOf(NullPointerException.class);
        assertThat(status(pending.enrollmentId())).isEqualTo(EnrollmentStatus.PENDING);
        assertThat(rejections(pending.enrollmentId())).isZero();
        assertThat(claimed(broken)).isFalse();
        assertThat(jdbc.queryForObject("SELECT archived_at IS NULL FROM course_enrollment_gate WHERE id = ?",
                Boolean.class, course.toString())).isTrue();
        processor.process(new CourseLifecycleNotice(broken.eventId(), broken.eventType(), course,
                broken.occurredAt(), "fixed"));
        assertThat(claimed(broken)).isTrue();
        assertThat(status(pending.enrollmentId())).isEqualTo(EnrollmentStatus.REJECTED);
    }

    @Test
    void concurrentArchiveAndRequestCannotLeavePendingEnrollment() throws Exception {
        var archive = notice("CourseArchived", "archive");
        UUID learner = UUID.randomUUID();
        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> a = executor.submit(() -> {
                awaitStart(start);
                processor.process(archive);
            });
            Future<?> b = executor.submit(() -> {
                awaitStart(start);
                try {
                    service.request(learner, course, "request");
                } catch (ApiException ex) {
                    assertThat(ex.getCode()).isEqualTo("COURSE_ARCHIVED");
                }
            });
            start.countDown();
            a.get(20, TimeUnit.SECONDS);
            b.get(20, TimeUnit.SECONDS);
            assertThat(enrollments.findByLearnerIdOrderByRequestedAtDesc(learner))
                    .allMatch(e -> e.getStatus() == EnrollmentStatus.REJECTED);
            assertThat(claimed(archive)).isTrue();
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private static void awaitStart(CountDownLatch start) {
        try {
            if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Start timed out");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }
    private Enrollment fixture(boolean complete) {
        Enrollment e = new Enrollment(UUID.randomUUID(), course, Instant.now());
        e.confirm(Instant.now());
        if (complete) e.complete(Instant.now());
        return enrollments.saveAndFlush(e);
    }
    private CourseLifecycleNotice notice(String type, String trace) {
        UUID id = UUID.randomUUID();
        events.add(id);
        return new CourseLifecycleNotice(id, type, course, Instant.now(), trace);
    }
    private boolean claimed(CourseLifecycleNotice notice) {
        return processed.findByConsumerNameAndEventId(CourseLifecycleProcessor.CONSUMER_NAME, notice.eventId()).isPresent();
    }
    private EnrollmentStatus status(UUID id) {
        return enrollments.findById(id).orElseThrow().getStatus();
    }
    private long rejections(UUID id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM outbox WHERE aggregate_id = ? AND event_type = 'EnrollmentRejected'",
                Long.class, id.toString());
    }
    @AfterEach
    void cleanup() {
        for (UUID id : events) jdbc.update("DELETE FROM processed_events WHERE event_id = ?", id.toString());
        jdbc.update("DELETE o FROM outbox o JOIN enrollments e ON e.id = o.aggregate_id WHERE e.course_id = ?", course.toString());
        jdbc.update("DELETE s FROM saga_state s JOIN enrollments e ON e.id = s.enrollment_id WHERE e.course_id = ?", course.toString());
        jdbc.update("DELETE FROM enrollments WHERE course_id = ?", course.toString());
        jdbc.update("DELETE FROM course_enrollment_gate WHERE id = ?", course.toString());
    }
}
