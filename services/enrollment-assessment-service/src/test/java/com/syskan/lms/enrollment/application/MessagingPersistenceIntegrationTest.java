package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class MessagingPersistenceIntegrationTest extends MySqlTestBase {
    private final UUID learner = UUID.randomUUID();
    private final UUID attempt = UUID.randomUUID();
    private final String trace = "4bf92f3577b34da6a3ce929d0e0e4736";
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired OutboxWriter writer;
    @Autowired OutboxRepository outbox;
    @Autowired ProcessedEventService processed;
    @Autowired ProcessedEventRepository processedEvents;
    @Autowired EntityManager em;

    @Test
    void writerPersistsCompleteEnvelopeWithMatchingIdAndKey() {
        OutboxEvent saved = append();
        UUID id = saved.getId();
        em.flush();
        em.clear();

        OutboxEvent event = outbox.findById(id).orElseThrow();
        var envelope = json.readTree(event.getPayload());
        assertThat(event.getAggregateType()).isEqualTo("ASSESSMENT_ATTEMPT");
        assertThat(event.getAggregateId()).isEqualTo(attempt);
        assertThat(event.getEventType()).isEqualTo("AssessmentGraded");
        assertThat(event.getTopic()).isEqualTo("lms.assessment.events");
        assertThat(event.getMessageKey()).isEqualTo(learner);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(event.getRetryCount()).isZero();
        assertThat(event.getVersion()).isZero();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(envelope.get("eventId").asText()).isEqualTo(id.toString());
        assertThat(envelope.get("eventType").asText()).isEqualTo(event.getEventType());
        assertThat(envelope.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(envelope.get("traceId").asText()).isEqualTo(trace);
        assertThat(Instant.parse(envelope.get("occurredAt").asText())).isEqualTo(event.getNextAttemptAt());
        assertThat(envelope.get("payload").get("learnerId").asText()).isEqualTo(learner.toString());
        assertThat(envelope.get("payload").get("passed").asBoolean()).isTrue();
        assertThat(envelope.get("payload").get("score").asInt()).isEqualTo(8);
    }

    @Test
    void dueQueryExcludesSentAndFutureRetriesAndRetryPersists() {
        OutboxEvent due = append();
        OutboxEvent delayed = append();
        OutboxEvent sent = append();
        OutboxEvent failed = append();
        Instant now = Instant.now();
        delayed.recordFailure(now.plusSeconds(300), 4);
        failed.recordFailure(now, 1);
        sent.markSent(now);
        em.flush();
        em.clear();

        assertThat(outbox.findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscCreatedAtAscIdAsc(
                OutboxStatus.NEW, now, PageRequest.of(0, 100)))
                .extracting(OutboxEvent::getId)
                .contains(due.getId())
                .doesNotContain(delayed.getId(), sent.getId(), failed.getId());
        OutboxEvent failedReloaded = outbox.findById(failed.getId()).orElseThrow();
        assertThat(failedReloaded.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(failedReloaded.getRetryCount()).isEqualTo(1);
        assertThat(failedReloaded.getPublishedAt()).isNull();
        OutboxEvent reloaded = outbox.findById(delayed.getId()).orElseThrow();
        assertThat(reloaded.getRetryCount()).isEqualTo(1);
        assertThat(reloaded.getNextAttemptAt()).isAfter(now);
        assertThat(outbox.findById(sent.getId()).orElseThrow().getPublishedAt()).isNotNull();
    }

    @Test
    void sagaCommandUsesEnrollmentPartitionKey() {
        UUID enrollmentId = UUID.randomUUID();
        OutboxEvent event = writer.append(learner, "ENROLLMENT", enrollmentId,
                MessagingEventType.VALIDATE_COURSE, trace,
                Map.of("enrollmentId", enrollmentId, "learnerId", learner,
                        "sagaId", UUID.randomUUID(), "courseId", UUID.randomUUID()));
        assertThat(event.getMessageKey()).isEqualTo(enrollmentId);
        assertThat(event.getTopic()).isEqualTo("lms.saga.enrollment.commands");
    }

    @Test
    void writerOmitsOptionalNullFieldsWithoutMutatingInput() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("enrollmentId", attempt);
        payload.put("courseId", UUID.randomUUID());
        payload.put("learnerId", learner);
        payload.put("reason", null);
        OutboxEvent saved = writer.append(learner, "ENROLLMENT", attempt,
                MessagingEventType.ENROLLMENT_CONFIRMED, trace, payload);
        UUID id = saved.getId();
        em.flush();
        em.clear();

        var data = json.readTree(outbox.findById(id).orElseThrow().getPayload()).get("payload");
        assertThat(data.has("reason")).isFalse();
        assertThat(data.get("learnerId").asText()).isEqualTo(learner.toString());
        assertThat(payload).containsKey("reason");
        assertThat(payload.get("reason")).isNull();
    }

    @Test
    void writerRejectsNullPartitionKey() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("learnerId", null);
        assertThatThrownBy(() -> writer.append(learner, "ASSESSMENT_ATTEMPT", attempt,
                MessagingEventType.ASSESSMENT_GRADED, trace, payload))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Missing partition key");
    }

    @Test
    void writerRejectsMissingPartitionKey() {
        assertThatThrownBy(() -> writer.append(learner, "ASSESSMENT_ATTEMPT", attempt,
                MessagingEventType.ASSESSMENT_GRADED, trace, Map.of("score", 8)))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Missing partition key");
    }

    @Test
    void claimIsIdempotentForEachLogicalConsumer() {
        UUID id = UUID.randomUUID();
        assertThat(processed.claim(id, "CourseValidated", "saga", learner)).isTrue();
        assertThat(processed.claim(id, "CourseValidated", "saga", learner)).isFalse();
        assertThat(processed.claim(id, "CourseValidated", "audit", learner)).isTrue();

        ProcessedEvent record = processedEvents.findByConsumerNameAndEventId("saga", id).orElseThrow();
        assertThat(record.getEventId()).isEqualTo(id);
        assertThat(record.getEventType()).isEqualTo("CourseValidated");
        assertThat(record.getConsumerName()).isEqualTo("saga");
        assertThat(record.getCreatedBy()).isEqualTo(learner.toString());
        assertThat(record.getProcessedAt()).isNotNull();
        assertThat(record.getVersion()).isZero();
    }

    private OutboxEvent append() {
        return writer.append(learner, "ASSESSMENT_ATTEMPT", attempt,
                MessagingEventType.ASSESSMENT_GRADED, trace,
                Map.of("attemptId", attempt, "assessmentId", UUID.randomUUID(),
                        "enrollmentId", UUID.randomUUID(), "courseId", UUID.randomUUID(),
                        "learnerId", learner, "score", 8, "maxScore", 10, "passed", true));
    }
}
