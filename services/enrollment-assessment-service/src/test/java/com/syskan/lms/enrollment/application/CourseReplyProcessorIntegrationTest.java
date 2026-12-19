package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.infrastructure.ProcessedEventRepository;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class CourseReplyProcessorIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final CourseValidationReply reply = new CourseValidationReply(UUID.randomUUID(),
            MessagingEventType.COURSE_VALIDATED, Instant.now(), "trace", UUID.randomUUID(),
            UUID.randomUUID(), course, null);

    @Autowired CourseReplyProcessor processor;
    @Autowired ProcessedEventService claims;
    @Autowired ProcessedEventRepository processed;
    @Autowired EnrollmentRepository enrollments;
    @Autowired JdbcTemplate jdbc;

    @Test
    void handlerAndClaimCommitOnceAndDuplicateDoesNotInvokeHandler() {
        AtomicInteger calls = new AtomicInteger();
        CourseReplyHandler handler = event -> {
            calls.incrementAndGet();
            enrollments.saveAndFlush(new Enrollment(learner, course, Instant.now()));
        };
        processor.process(reply, handler);
        processor.process(reply, handler);
        assertThat(calls.get()).isEqualTo(1);
        assertThat(businessRows()).isEqualTo(1);
        var claim = processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME,
                reply.eventId()).orElseThrow();
        assertThat(claim.getCreatedBy()).isEqualTo("system");
        assertThat(claim.getEventType()).isEqualTo("CourseValidated");
    }

    @Test
    void deadlockRollsBackBusinessAndClaimThenRedeliveryUsesFreshTransaction() {
        assertThatThrownBy(() -> processor.process(reply, event -> {
            enrollments.saveAndFlush(new Enrollment(learner, course, Instant.now()));
            throw new DeadlockLoserDataAccessException("simulated deadlock", null);
        })).isInstanceOf(DeadlockLoserDataAccessException.class);
        assertThat(businessRows()).isZero();
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME,
                reply.eventId())).isEmpty();

        processor.process(reply, event -> enrollments.saveAndFlush(new Enrollment(learner, course, Instant.now())));
        assertThat(businessRows()).isEqualTo(1);
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME,
                reply.eventId())).isPresent();
    }

    @Test
    void systemClaimRequiresExistingTransaction() {
        assertThatThrownBy(() -> claims.claimSystem(reply.eventId(), "CourseValidated", "saga"))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private int businessRows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE learner_id = ? AND course_id = ?",
                Integer.class, learner.toString(), course.toString());
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM processed_events WHERE event_id = ?", reply.eventId().toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ? AND course_id = ?",
                learner.toString(), course.toString());
    }
}
