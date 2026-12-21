package com.syskan.lms.enrollment.domain;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class OutboxDomainTest {
    private final Instant now = Instant.parse("2026-12-18T15:00:00.123456789Z");

    @Test
    void retryKeepsIdentityAndPayloadAndSentIsFinal() {
        UUID eventId = UUID.randomUUID(), actor = UUID.randomUUID();
        UUID aggregate = UUID.randomUUID(), learner = UUID.randomUUID();
        OutboxEvent event = new OutboxEvent(eventId, actor, "ASSESSMENT_ATTEMPT",
                aggregate, "AssessmentGraded", "lms.assessment.events", learner, "{}", now);

        assertThat(event.getId()).isEqualTo(eventId);
        assertThat(event.getCreatedBy()).isEqualTo(actor.toString());
        assertThat(event.getAggregateType()).isEqualTo("ASSESSMENT_ATTEMPT");
        assertThat(event.getAggregateId()).isEqualTo(aggregate);
        assertThat(event.getEventType()).isEqualTo("AssessmentGraded");
        assertThat(event.getTopic()).isEqualTo("lms.assessment.events");
        assertThat(event.getMessageKey()).isEqualTo(learner);
        assertThat(event.getPayload()).isEqualTo("{}");
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isZero();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getNextAttemptAt()).isEqualTo(Instant.parse("2026-12-18T15:00:00.123456Z"));

        event.recordFailure(now.plusSeconds(5), 4);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getNextAttemptAt()).isEqualTo(Instant.parse("2026-12-18T15:00:05.123456Z"));
        assertThat(event.getId()).isEqualTo(eventId);
        assertThat(event.getPayload()).isEqualTo("{}");

        event.markSent(now.plusSeconds(6));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getPublishedAt()).isEqualTo(Instant.parse("2026-12-18T15:00:06.123456Z"));
        assertThatThrownBy(() -> event.markSent(now)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> event.recordFailure(now, 4)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void exhaustedEventIsTerminalAndRetainsIdentityAndPayload() {
        UUID id = UUID.randomUUID();
        OutboxEvent event = new OutboxEvent(id, UUID.randomUUID(), "ENROLLMENT",
                UUID.randomUUID(), "EnrollmentRequested", "lms.enrollment.events",
                UUID.randomUUID(), "{}", now);

        event.recordFailure(now.plusSeconds(5), 2);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        event.recordFailure(now.plusSeconds(10), 2);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getRetryCount()).isEqualTo(2);
        assertThat(event.getId()).isEqualTo(id);
        assertThat(event.getPayload()).isEqualTo("{}");
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getNextAttemptAt()).isEqualTo(Instant.parse("2026-12-18T15:00:05.123456Z"));
        assertThatThrownBy(() -> event.recordFailure(now, 2)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> event.markSent(now)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void invalidAttemptLimitDoesNotMutateEvent() {
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), UUID.randomUUID(), "ENROLLMENT",
                UUID.randomUUID(), "EnrollmentRequested", "lms.enrollment.events",
                UUID.randomUUID(), "{}", now);
        assertThatThrownBy(() -> event.recordFailure(now, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isZero();
    }
}
