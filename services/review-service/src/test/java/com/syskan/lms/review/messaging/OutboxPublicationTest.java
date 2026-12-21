package com.syskan.lms.review.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.syskan.lms.review.domain.OutboxEvent;
import com.syskan.lms.review.domain.OutboxStatus;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.common.errors.TimeoutException;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class OutboxPublicationTest {

    private final OutboxRepository outbox = mock(OutboxRepository.class);
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final OutboxPublication publication = new OutboxPublication(outbox, kafka, Tracer.NOOP, 2, 1000, 500);

    @Test
    void sendsDueEventAndMarksItSent() {
        OutboxEvent event = event();
        when(outbox.findByIdForUpdate(event.getId())).thenReturn(Optional.of(event));
        when(kafka.send("lms.review.events", event.getMessageKey().toString(), event.getPayload()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        assertThat(publication.publish(event.getId())).isTrue();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getPublishedAt()).isNotNull();
    }

    @Test
    void skipsMissingOrNotDueEvents() {
        UUID missing = UUID.randomUUID();
        when(outbox.findByIdForUpdate(missing)).thenReturn(Optional.empty());
        OutboxEvent sent = event();
        sent.markSent(Instant.now());
        when(outbox.findByIdForUpdate(sent.getId())).thenReturn(Optional.of(sent));
        OutboxEvent later = event();
        later.recordFailure(Instant.now().plusSeconds(60), 5);
        when(outbox.findByIdForUpdate(later.getId())).thenReturn(Optional.of(later));

        assertThat(publication.publish(missing)).isFalse();
        assertThat(publication.publish(sent.getId())).isFalse();
        assertThat(publication.publish(later.getId())).isFalse();
        verify(kafka, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void failedSendIsRetriedThenMarkedFailed() {
        OutboxEvent event = event();
        when(outbox.findByIdForUpdate(event.getId())).thenReturn(Optional.of(event));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new TimeoutException("broker down")));

        assertThat(publication.publish(event.getId())).isFalse();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getNextAttemptAt()).isAfter(Instant.now());
    }

    @Test
    void sendThatThrowsImmediatelyCountsAsAFailure() {
        OutboxEvent event = event();
        when(outbox.findByIdForUpdate(event.getId())).thenReturn(Optional.of(event));
        when(kafka.send(anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("closed"));

        assertThat(publication.publish(event.getId())).isFalse();
        assertThat(event.getRetryCount()).isEqualTo(1);
    }

    @Test
    void ackThatNeverArrivesTimesOut() {
        OutboxEvent event = event();
        when(outbox.findByIdForUpdate(event.getId())).thenReturn(Optional.of(event));
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        assertThat(publication.publish(event.getId())).isFalse();
        assertThat(event.getRetryCount()).isEqualTo(1);
    }

    @Test
    void interruptionRollsBackInsteadOfCountingAFailure() {
        OutboxEvent event = event();
        when(outbox.findByIdForUpdate(event.getId())).thenReturn(Optional.of(event));
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> publication.publish(event.getId())).isInstanceOf(IllegalStateException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
        assertThat(event.getRetryCount()).isZero();
    }

    @Test
    void readsOnlyRealTraceIdsFromTheEnvelope() {
        assertThat(OutboxPublication.traceIdOf("{\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\"}"))
                .isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(OutboxPublication.traceIdOf("{\"traceId\":\"req-123\"}")).isNull();
        assertThat(OutboxPublication.traceIdOf("{\"traceId\":null}")).isNull();
        assertThat(OutboxPublication.traceIdOf("{}")).isNull();
        assertThat(OutboxPublication.traceIdOf("not json")).isNull();
    }

    @Test
    void sendsInsideTheStoredTraceWhenThereIsOne() {
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "Review", UUID.randomUUID(), "ReviewCreated",
                "lms.review.events", UUID.randomUUID(), "{\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\"}");
        when(outbox.findByIdForUpdate(event.getId())).thenReturn(Optional.of(event));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        assertThat(publication.publish(event.getId())).isTrue();
        try (var scope = publication.continueTrace(null)) {
            assertThat(scope).isNotNull();
        }
    }

    private static OutboxEvent event() {
        UUID id = UUID.randomUUID();
        return new OutboxEvent(id, "Review", UUID.randomUUID(), "ReviewCreated", "lms.review.events",
                UUID.randomUUID(), "{\"eventId\":\"" + id + "\"}");
    }
}
