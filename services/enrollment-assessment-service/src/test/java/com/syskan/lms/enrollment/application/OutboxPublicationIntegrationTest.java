package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real MySQL transaction/locking tests. The Kafka boundary is mocked until broker tests in Batch 4D. */
@SpringBootTest(properties = {"lms.outbox.max-attempts=2", "lms.outbox.retry-delay-ms=5000"})
class OutboxPublicationIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID();
    private final String topic = "lms.enrollment.events";

    @Autowired OutboxWriter writer;
    @Autowired OutboxRepository outbox;
    @Autowired OutboxPublicationService publication;
    @Autowired PlatformTransactionManager transactions;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean KafkaTemplate<String, String> kafka;

    @Test
    void acknowledgedEventCommitsSentAndIsNotReplayed() {
        OutboxEvent event = append();
        String storedPayload = find(event).getPayload();
        when(kafka.send(eq(topic), eq(learner.toString()), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));
        publication.publish(event.getId());
        OutboxEvent saved = find(event);
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(saved.getPublishedAt()).isNotNull();
        assertThat(saved.getVersion()).isEqualTo(1L);

        publication.publish(event.getId());
        verify(kafka, times(1)).send(topic, learner.toString(), storedPayload);
    }

    @Test
    void failuresPersistRetryThenTerminalStateWithoutChangingPayload() {
        OutboxEvent event = append();
        when(kafka.send(eq(topic), eq(learner.toString()), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker failure")));
        publication.publish(event.getId());
        OutboxEvent retry = find(event);
        assertThat(retry.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(retry.getRetryCount()).isEqualTo(1);
        assertThat(retry.getNextAttemptAt()).isAfter(event.getNextAttemptAt());

        // Force the scheduled retry to be due without sleeping.
        jdbc.update("UPDATE outbox SET next_attempt_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND WHERE id = ?",
                event.getId().toString());
        publication.publish(event.getId());
        OutboxEvent failed = find(event);
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(failed.getRetryCount()).isEqualTo(2);
        assertThat(failed.getPayload()).isEqualTo(retry.getPayload());
        assertThat(failed.getPublishedAt()).isNull();
        publication.publish(event.getId());
        verify(kafka, times(2)).send(eq(topic), eq(learner.toString()), anyString());
    }

    @Test
    void concurrentPublishersWaitForAcknowledgmentAndSendOnlyOnce() throws Exception {
        OutboxEvent event = append();
        CompletableFuture<SendResult<String, String>> pending = new CompletableFuture<>();
        CountDownLatch sendStarted = new CountDownLatch(1);
        when(kafka.send(eq(topic), eq(learner.toString()), anyString())).thenAnswer(invocation -> {
            sendStarted.countDown();
            return pending;
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = pool.submit(() -> publication.publish(event.getId()));
            assertThat(sendStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(find(event).getStatus()).isEqualTo(OutboxStatus.NEW);
            CountDownLatch secondStarted = new CountDownLatch(1);
            Future<?> second = pool.submit(() -> {
                secondStarted.countDown();
                publication.publish(event.getId());
            });
            assertThat(secondStarted.await(5, TimeUnit.SECONDS)).isTrue();
            // The second transaction cannot complete while the first holds the row lock.
            assertThatThrownBy(() -> second.get(200, TimeUnit.MILLISECONDS))
                    .isInstanceOf(TimeoutException.class);
            pending.complete(null);
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
            assertThat(find(event).getStatus()).isEqualTo(OutboxStatus.SENT);
            verify(kafka, times(1)).send(eq(topic), eq(learner.toString()), anyString());
        } finally {
            pending.completeExceptionally(new IllegalStateException("test cleanup"));
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private OutboxEvent append() {
        return new TransactionTemplate(transactions).execute(status -> writer.append(
                learner, "ENROLLMENT", enrollment, MessagingEventType.ENROLLMENT_REQUESTED,
                "4bf92f3577b34da6a3ce929d0e0e4736",
                Map.of("enrollmentId", enrollment, "learnerId", learner, "courseId", UUID.randomUUID())));
    }

    private OutboxEvent find(OutboxEvent event) {
        return outbox.findById(event.getId()).orElseThrow();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
    }
}
