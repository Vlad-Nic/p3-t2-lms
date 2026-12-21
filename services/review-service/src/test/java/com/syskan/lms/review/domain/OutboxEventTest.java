package com.syskan.lms.review.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxEventTest {

    @Test
    void newEventIsDueNow() {
        OutboxEvent event = event();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isZero();
        assertThat(event.getCreatedBy()).isEqualTo("system");
        assertThat(event.isDue(Instant.now().plusSeconds(1))).isTrue();
        assertThat(event.isDue(event.getNextAttemptAt().minusSeconds(1))).isFalse();
    }

    @Test
    void markSentStopsFurtherAttempts() {
        OutboxEvent event = event();
        Instant sent = Instant.parse("2026-12-20T15:00:00.123456789Z");

        event.markSent(sent);

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getPublishedAt()).isEqualTo(Instant.parse("2026-12-20T15:00:00.123456Z"));
        assertThat(event.isDue(Instant.now().plusSeconds(60))).isFalse();
    }

    @Test
    void failuresRetryUntilMaxAttemptsThenFail() {
        OutboxEvent event = event();
        Instant retryAt = Instant.now().plusSeconds(30);

        event.recordFailure(retryAt, 2);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.isDue(Instant.now())).isFalse();
        assertThat(event.isDue(retryAt)).isTrue();

        event.recordFailure(retryAt.plusSeconds(30), 2);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getRetryCount()).isEqualTo(2);
        assertThat(event.isDue(Instant.now().plusSeconds(600))).isFalse();
    }

    @Test
    void timestampsAreSetOnPersistAndUpdate() throws Exception {
        OutboxEvent event = event();
        event.onCreate();
        assertThat(event.getCreatedAt()).isEqualTo(event.getUpdatedAt());
        assertThat(event.getCreatedAt().getNano() % 1000).isZero();

        Thread.sleep(2);
        event.onUpdate();
        assertThat(event.getUpdatedAt()).isAfter(event.getCreatedAt());
    }

    @Test
    void requiredFieldsAreChecked() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> new OutboxEvent(null, "Review", id, "ReviewCreated", "t", id, "{}"))
                .isInstanceOf(NullPointerException.class).hasMessage("eventId is required");
        assertThatThrownBy(() -> new OutboxEvent(id, "Review", id, "ReviewCreated", "t", id, null))
                .isInstanceOf(NullPointerException.class).hasMessage("payload is required");
    }

    private static OutboxEvent event() {
        UUID id = UUID.randomUUID();
        return new OutboxEvent(id, "Review", UUID.randomUUID(), "ReviewCreated", "lms.review.events",
                UUID.randomUUID(), "{\"eventId\":\"" + id + "\"}");
    }
}
