package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import com.syskan.lms.enrollment.infrastructure.ProcessedEventRepository;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

/** No outer test transaction: verify actual commit, rollback and competing claims. */
@SpringBootTest
class MessagingTransactionIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
    private final UUID receivedEvent = UUID.randomUUID();
    private final String trace = "4bf92f3577b34da6a3ce929d0e0e4736";
    @Autowired OutboxWriter writer;
    @Autowired OutboxRepository outbox;
    @Autowired ProcessedEventService processed;
    @Autowired ProcessedEventRepository processedEvents;
    @Autowired EnrollmentRepository enrollments;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JdbcTemplate jdbc;

    @Test
    void outboxAndBusinessRowCommitTogether() {
        UUID[] ids = new TransactionTemplate(transactionManager).execute(status -> {
            Enrollment enrollment = enrollments.save(new Enrollment(learner, course, Instant.now()));
            return new UUID[]{enrollment.getId(), append(enrollment.getId())};
        });
        assertThat(enrollments.findById(ids[0])).isPresent();
        assertThat(outbox.findById(ids[1])).isPresent();
    }

    @Test
    void outboxAndBusinessRowRollBackTogether() {
        UUID[] ids = new TransactionTemplate(transactionManager).execute(status -> {
            Enrollment enrollment = enrollments.save(new Enrollment(learner, course, Instant.now()));
            UUID eventId = append(enrollment.getId());
            status.setRollbackOnly();
            return new UUID[]{enrollment.getId(), eventId};
        });
        assertThat(enrollments.findById(ids[0])).isEmpty();
        assertThat(outbox.findById(ids[1])).isEmpty();
    }

    @Test
    void claimRollsBackAndCanBeRetried() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            assertThat(claim()).isTrue();
            status.setRollbackOnly();
        });
        assertThat(processedEvents.findByConsumerNameAndEventId("saga", receivedEvent)).isEmpty();
        Boolean first = tx.execute(status -> claim());
        Boolean duplicate = tx.execute(status -> claim());
        assertThat(first).isTrue();
        assertThat(duplicate).isFalse();
    }

    @Test
    void concurrentTransactionsClaimEventOnlyOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> task = () -> {
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Start timed out");
            }
            return new TransactionTemplate(transactionManager).execute(status -> claim());
        };
        try {
            Future<Boolean> first = pool.submit(task);
            Future<Boolean> second = pool.submit(task);
            start.countDown();
            assertThat(first.get(20, TimeUnit.SECONDS))
                    .isNotEqualTo(second.get(20, TimeUnit.SECONDS));
            assertThat(processedEvents.findByConsumerNameAndEventId("saga", receivedEvent)).isPresent();
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void helpersRequireAnExistingBusinessTransaction() {
        assertThatThrownBy(() -> append(UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(this::claim)
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private boolean claim() {
        return processed.claim(receivedEvent, "CourseValidated", "saga", learner);
    }

    private UUID append(UUID enrollmentId) {
        return writer.append(learner, "ENROLLMENT", enrollmentId,
                MessagingEventType.ENROLLMENT_REQUESTED, trace,
                Map.of("enrollmentId", enrollmentId, "learnerId", learner, "courseId", course))
                .getId();
    }

    @AfterEach
    void cleanUpCommittedFixtures() {
        jdbc.update("DELETE FROM processed_events WHERE event_id = ?", receivedEvent.toString());
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
        jdbc.update("DELETE FROM enrollments WHERE learner_id = ? AND course_id = ?",
                learner.toString(), course.toString());
    }
}
