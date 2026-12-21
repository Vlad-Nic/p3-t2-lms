package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class EnrollmentLifecycleIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-20T12:00:00.123456Z");
    private final String trace = "4bf92f3577b34da6a3ce929d0e0e4736";
    @Autowired EnrollmentLifecycleService lifecycle;
    @Autowired EnrollmentRepository enrollments;
    @Autowired OutboxRepository outbox;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;

    @Test
    void completionCommitsExactlyOneEventAndPreservesDecisionTimestamp() {
        Enrollment e = confirmed();
        Instant completion = now.plusSeconds(10);
        assertThat(lifecycle.complete(e.getId(), completion, trace)).isTrue();
        assertThat(lifecycle.complete(e.getId(), completion.plusSeconds(1), trace)).isFalse();

        Enrollment stored = enrollments.findById(e.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
        assertThat(stored.getCompletedAt()).isEqualTo(completion);
        assertThat(stored.getDecidedAt()).isEqualTo(now);
        assertThat(events()).hasSize(1);
        OutboxEvent event = events().getFirst();
        assertThat(event.getEventType()).isEqualTo("EnrollmentCompleted");
        assertThat(event.getTopic()).isEqualTo("lms.enrollment.events");
        assertThat(event.getMessageKey()).isEqualTo(learner);
        assertThat(event.getAggregateId()).isEqualTo(e.getId());
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        var envelope = JsonMapper.builder().build().readTree(event.getPayload());
        assertThat(envelope.path("eventId").asText()).isEqualTo(event.getId().toString());
        assertThat(envelope.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(envelope.path("traceId").asText()).isEqualTo(trace);
        var payload = envelope.path("payload");
        assertThat(payload.path("enrollmentId").asText()).isEqualTo(e.getId().toString());
        assertThat(payload.path("learnerId").asText()).isEqualTo(learner.toString());
        assertThat(payload.path("courseId").asText()).isEqualTo(course.toString());
        assertThat(payload.path("completedAt").asText()).isEqualTo(completion.toString());
    }

    @Test
    void absentPendingAndRejectedEnrollmentsDoNotComplete() {
        assertThat(lifecycle.complete(UUID.randomUUID(), now, trace)).isFalse();
        Enrollment pending = enrollments.saveAndFlush(new Enrollment(learner, course, now));
        assertThat(lifecycle.complete(pending.getId(), now, trace)).isFalse();
        assertThat(enrollments.findById(pending.getId()).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.PENDING);
        pending.reject("COURSE_NOT_PUBLISHED", now);
        enrollments.saveAndFlush(pending);
        assertThat(lifecycle.complete(pending.getId(), now, trace)).isFalse();
        assertThat(events()).isEmpty();
    }

    @Test
    void completionAndOutboxRollBackTogether() {
        Enrollment e = confirmed();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            assertThat(lifecycle.complete(e.getId(), now.plusSeconds(1), trace)).isTrue();
            status.setRollbackOnly();
        });
        Enrollment stored = enrollments.findById(e.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
        assertThat(stored.getCompletedAt()).isNull();
        assertThat(events()).isEmpty();
    }

    @Test
    void competingCompletionsEmitOnlyOneEvent() throws Exception {
        Enrollment e = confirmed();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> task = () -> {
            if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
            return lifecycle.complete(e.getId(), now.plusSeconds(1), trace);
        };
        try {
            Future<Boolean> a = pool.submit(task);
            Future<Boolean> b = pool.submit(task);
            start.countDown();
            assertThat(a.get(20, TimeUnit.SECONDS)).isNotEqualTo(b.get(20, TimeUnit.SECONDS));
            assertThat(events()).hasSize(1);
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private Enrollment confirmed() {
        Enrollment e = new Enrollment(learner, course, now.minusSeconds(1));
        e.confirm(now);
        return enrollments.saveAndFlush(e);
    }

    private List<OutboxEvent> events() {
        return outbox.findAll().stream().filter(e -> e.getCreatedBy().equals(learner.toString())).toList();
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ?", learner.toString());
    }
}
