package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class ContentCompletionIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final Instant confirmedAt = Instant.parse("2026-12-20T12:00:00Z");
    @Autowired ContentCompletionProcessor processor;
    @Autowired EnrollmentRepository enrollments;
    @Autowired ProcessedEventRepository processed;
    @Autowired JdbcTemplate jdbc;

    @Test
    void completesOnlyMatchingConfirmedEnrollmentAndSuppressesDuplicates() {
        Enrollment e = confirmed();
        var completion = event(confirmedAt.plusSeconds(1), "trace");
        processor.process(completion);
        processor.process(completion);
        processor.process(event(confirmedAt.plusSeconds(2), "different-event"));
        Enrollment stored = enrollments.findById(e.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
        assertThat(stored.getCompletedAt()).isEqualTo(completion.occurredAt());
        assertThat(claimed(completion)).isTrue();
        assertThat(eventCount()).isEqualTo(1L);
    }

    @Test
    void missingPendingAndStaleCompletionAreAcknowledgedWithoutMutation() {
        var missing = event(confirmedAt, "trace");
        processor.process(missing);
        assertThat(claimed(missing)).isTrue();
        Enrollment e = enrollments.saveAndFlush(new Enrollment(learner, course, confirmedAt.minusSeconds(1)));
        processor.process(event(confirmedAt, "pending"));
        assertThat(enrollments.findById(e.getId()).orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.PENDING);
        e.confirm(confirmedAt);
        enrollments.saveAndFlush(e);
        processor.process(event(confirmedAt.minusSeconds(1), "stale"));
        assertThat(enrollments.findById(e.getId()).orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
        var wrongCourse = new ContentCompletion(UUID.randomUUID(), learner, UUID.randomUUID(),
                confirmedAt.plusSeconds(1), "wrong-course");
        processor.process(wrongCourse);
        assertThat(eventCount()).isZero();
        processor.process(event(confirmedAt.plusSeconds(1), "valid"));
        assertThat(eventCount()).isEqualTo(1L);
    }

    @Test
    void outboxFailureRollsBackEnrollmentAndClaimSoRetryCanSucceed() {
        Enrollment e = confirmed();
        var broken = event(confirmedAt.plusSeconds(1), null);
        assertThatThrownBy(() -> processor.process(broken)).isInstanceOf(NullPointerException.class);
        assertThat(enrollments.findById(e.getId()).orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
        assertThat(claimed(broken)).isFalse();
        assertThat(eventCount()).isZero();
        processor.process(new ContentCompletion(broken.eventId(), learner, course, broken.occurredAt(), "fixed"));
        assertThat(claimed(broken)).isTrue();
        assertThat(eventCount()).isEqualTo(1L);
    }

    private Enrollment confirmed() {
        Enrollment e = new Enrollment(learner, course, confirmedAt.minusSeconds(1));
        e.confirm(confirmedAt);
        return enrollments.saveAndFlush(e);
    }

    private ContentCompletion event(Instant time, String trace) {
        return new ContentCompletion(UUID.randomUUID(), learner, course, time, trace);
    }
    private boolean claimed(ContentCompletion event) {
        return processed.findByConsumerNameAndEventId(ContentCompletionProcessor.CONSUMER_NAME, event.eventId()).isPresent();
    }
    private long eventCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM outbox WHERE created_by = ? AND event_type = 'EnrollmentCompleted'",
                Long.class, learner.toString());
    }
    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM processed_events WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ?", learner.toString());
    }
}
