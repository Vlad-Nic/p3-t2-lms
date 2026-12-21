package com.syskan.lms.course.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.syskan.lms.course.domain.OutboxEvent;
import com.syskan.lms.course.domain.OutboxStatus;
import com.syskan.lms.course.domain.ProcessedEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class OutboxRelayTest {
    private static final Instant NOW = Instant.parse("2026-12-20T15:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    @SuppressWarnings("unchecked")
    void marksOutboxRowSentAfterBrokerAck() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        UUID id = UUID.randomUUID();
        OutboxEvent event = new OutboxEvent(
                id, "Course", id, "CoursePublished", "lms.course.events", id,
                "{\"eventId\":\"" + id + "\"}", LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));

        when(repo.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(eq(OutboxStatus.NEW), any()))
                .thenReturn(List.of(event));
        when(kafka.send("lms.course.events", id.toString(), event.getPayload()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        OutboxRelay relay = new OutboxRelay(repo, kafka, CLOCK, 2, 1000L);

        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getPublishedAt()).isEqualTo(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
        assertThat(event.getRetryCount()).isZero();
    }

    @Test
    @SuppressWarnings("unchecked")
    void retriesOnFailureThenMarksFailedAtMaxAttempts() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        UUID id = UUID.randomUUID();
        OutboxEvent event = new OutboxEvent(
                id, "Course", id, "CourseArchived", "lms.course.events", id,
                "{\"eventId\":\"" + id + "\"}", LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));

        when(repo.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(eq(OutboxStatus.NEW), any()))
                .thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new RuntimeException("Broker unavailable"));
        when(kafka.send("lms.course.events", id.toString(), event.getPayload())).thenReturn(failed);

        OutboxRelay relay = new OutboxRelay(repo, kafka, CLOCK, 2, 1000L);

        assertThat(relay.publishPending()).isZero();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getNextAttemptAt()).isAfter(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));

        assertThat(relay.publishPending()).isZero();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getRetryCount()).isEqualTo(2);
    }

    @Test
    void processedEventStoresConsumerAndEventMetadata() {
        UUID eventId = UUID.randomUUID();
        LocalDateTime processedAt = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);
        ProcessedEvent record = new ProcessedEvent(eventId, "ValidateCourse", "course-validate-saga", processedAt);

        assertThat(record.getEventId()).isEqualTo(eventId);
        assertThat(record.getEventType()).isEqualTo("ValidateCourse");
        assertThat(record.getConsumerName()).isEqualTo("course-validate-saga");
        assertThat(record.getProcessedAt()).isEqualTo(processedAt);
    }
}
