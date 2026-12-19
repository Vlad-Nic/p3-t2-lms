package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutboxPublicationServiceTest {
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final OutboxRetryPolicy retries = new OutboxRetryPolicy(2);
    private final OutboxPublicationService service =
            new OutboxPublicationService(outbox, kafka, retries, 5000, 10);

    @Test
    void skipsMissingFutureAndTerminalRows() {
        UUID missing = UUID.randomUUID();
        when(outbox.findByIdForUpdate(missing)).thenReturn(Optional.empty());
        service.publish(missing);

        OutboxEvent future = event(Instant.now().plusSeconds(60));
        service.publish(future.getId());
        OutboxEvent sent = event(Instant.now().minusSeconds(1));
        sent.markSent(Instant.now());
        service.publish(sent.getId());
        OutboxEvent failed = event(Instant.now().minusSeconds(1));
        failed.recordFailure(Instant.now(), 1);
        service.publish(failed.getId());
        verifyNoInteractions(kafka);
    }

    @Test
    void acknowledgmentMarksSentWithExactStoredKeyAndPayload() {
        OutboxEvent row = event(Instant.now().minusSeconds(1));
        when(kafka.send(row.getTopic(), row.getMessageKey().toString(), row.getPayload()))
                .thenReturn(CompletableFuture.completedFuture(null));
        service.publish(row.getId());
        assertThat(row.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(row.getPublishedAt()).isNotNull();
        assertThat(row.getRetryCount()).isZero();
        verify(kafka).send(row.getTopic(), row.getMessageKey().toString(), row.getPayload());
    }

    @Test
    void exceptionallyCompletedSendSchedulesRetry() {
        OutboxEvent row = event(Instant.now().minusSeconds(1));
        when(kafka.send(row.getTopic(), row.getMessageKey().toString(), row.getPayload()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker failure")));
        Instant before = Instant.now();
        service.publish(row.getId());
        assertThat(row.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(row.getRetryCount()).isEqualTo(1);
        assertThat(row.getNextAttemptAt()).isAfter(before.plusSeconds(4));
        assertThat(row.getPublishedAt()).isNull();
    }

    @Test
    void synchronousSendFailureCountsTowardLimit() {
        OutboxEvent row = event(Instant.now().minusSeconds(1));
        row.recordFailure(Instant.now().minusSeconds(1), 2);
        when(kafka.send(row.getTopic(), row.getMessageKey().toString(), row.getPayload()))
                .thenThrow(new IllegalStateException("send failed"));
        service.publish(row.getId());
        assertThat(row.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(row.getRetryCount()).isEqualTo(2);
        assertThat(row.getPublishedAt()).isNull();
    }

    @Test
    void acknowledgmentTimeoutIsNotSuccess() {
        OutboxEvent row = event(Instant.now().minusSeconds(1));
        CompletableFuture<SendResult<String, String>> pending = new CompletableFuture<>();
        when(kafka.send(row.getTopic(), row.getMessageKey().toString(), row.getPayload()))
                .thenReturn(pending);
        service.publish(row.getId());
        assertThat(row.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(row.getRetryCount()).isEqualTo(1);
        assertThat(row.getPublishedAt()).isNull();
    }

    @Test
    void interruptedWaitPreservesInterruptAndLeavesRowUnchanged() {
        OutboxEvent row = event(Instant.now().minusSeconds(1));
        when(kafka.send(row.getTopic(), row.getMessageKey().toString(), row.getPayload()))
                .thenReturn(new CompletableFuture<>());
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> service.publish(row.getId()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            assertThat(row.getStatus()).isEqualTo(OutboxStatus.NEW);
            assertThat(row.getRetryCount()).isZero();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void rejectsNonPositiveTiming() {
        assertThatThrownBy(() -> new OutboxPublicationService(outbox, kafka, retries, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OutboxPublicationService(outbox, kafka, retries, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private OutboxEvent event(Instant due) {
        var row = new OutboxEvent(UUID.randomUUID(), UUID.randomUUID(), "ENROLLMENT",
                UUID.randomUUID(), "EnrollmentRequested", "lms.enrollment.events",
                UUID.randomUUID(), "{}", due);
        when(outbox.findByIdForUpdate(row.getId())).thenReturn(Optional.of(row));
        return row;
    }
}
