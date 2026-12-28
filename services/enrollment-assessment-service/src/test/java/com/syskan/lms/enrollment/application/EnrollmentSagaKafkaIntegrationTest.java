package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Broker-backed saga contract test, simulating only the not-yet-implemented course responder. */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EnrollmentSagaKafkaIntegrationTest extends MySqlTestBase {
    private static final String COMMANDS = "lms.saga.enrollment.commands";
    private static final String REPLIES = "lms.saga.enrollment.replies";
    private static final String EVENTS = "lms.enrollment.events";
    private static final String COMPLETION = ContentCompletionDecoder.TOPIC;
    private static final String COURSE_EVENTS = CourseLifecycleDecoder.TOPIC;
    private static final int PARTITIONS = 3;
    private static final Duration WAIT = Duration.ofSeconds(45);

    private static final KafkaContainer KAFKA = new KafkaContainer(
            DockerImageName.parse("apache/kafka:4.0.0"))
            .withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false")
            .withStartupAttempts(3);

    static {
        KAFKA.start();
    }

    @DynamicPropertySource
    static void brokerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.consumer.group-id", () -> "enrollment-real-handler-it");
        registry.add("lms.messaging.retry-delay-ms", () -> 100);
        // Slow local Docker machines should not turn a happy-path contract test into a timeout test.
        // Separate MySQL tests exercise the real default 30-second deadline and boundary.
        registry.add("lms.saga.validation-timeout-ms", () -> 300000);
    }

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KafkaListenerEndpointRegistry registry;
    @Autowired EnrollmentSagaService service;
    @Autowired EnrollmentSagaRepository sagas;
    @Autowired EnrollmentRepository enrollments;
    @Autowired ContentCompletionDecoder completionDecoder;
    @Autowired OutboxRepository outbox;
    @Autowired OutboxPublicationService publication;
    @Autowired ProcessedEventRepository processed;
    @Autowired JdbcTemplate jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final Set<UUID> learners = new HashSet<>(), replyIds = new HashSet<>();
    private Admin admin;
    private MessageListenerContainer listener;
    private MessageListenerContainer completionListener;
    private MessageListenerContainer lifecycleListener;
    private final Set<UUID> courses = new HashSet<>();

    @BeforeAll
    void startListener() throws Exception {
        admin = Admin.create(Map.of("bootstrap.servers", KAFKA.getBootstrapServers()));
        admin.createTopics(List.of(COMMANDS, REPLIES, REPLIES + ".DLT", EVENTS,
                COMPLETION, COMPLETION + ".DLT", COURSE_EVENTS, COURSE_EVENTS + ".DLT").stream()
                .map(name -> new NewTopic(name, PARTITIONS, (short) 1)).toList())
                .all().get(30, TimeUnit.SECONDS);
        listener = start("enrollment-course-replies");
        completionListener = start("enrollment-content-completion");
        lifecycleListener = start("enrollment-course-lifecycle");
    }

    private MessageListenerContainer start(String id) {
        MessageListenerContainer container = registry.getListenerContainer(id);
        assertThat(container).isNotNull();
        assertThat(container.isRunning()).isFalse();
        container.start();
        await().atMost(WAIT).until(() -> {
            var assigned = container.getAssignedPartitions();
            return assigned != null && assigned.size() == PARTITIONS;
        });
        return container;
    }

    @Test
    void actualOutboxBrokerAndReplyListenerConfirmAndCompensate() throws Exception {
        exercise(true);
        exercise(false);
    }

    @Test
    void actualCompletionAndArchiveListenersEmitEventsAndDeadLetterInvalidMessages() throws Exception {
        UUID course = UUID.randomUUID(), learner = UUID.randomUUID(), pendingLearner = UUID.randomUUID();
        courses.add(course);
        learners.add(learner);
        learners.add(pendingLearner);
        Instant confirmedAt = Instant.now().minusSeconds(5);
        Enrollment enrollment = new Enrollment(learner, course, confirmedAt.minusSeconds(1));
        enrollment.confirm(confirmedAt);
        enrollments.saveAndFlush(enrollment);
        var pending = service.request(pendingLearner, course, "request");
        String completion = json.writeValueAsString(Map.of("learnerId", learner.toString(),
                "courseId", course.toString(), "occurredAt", Instant.now().toString()));
        var decoded = completionDecoder.decode(new ConsumerRecord<>(COMPLETION, 0, 0L,
                learner.toString(), completion));
        replyIds.add(decoded.eventId());
        kafka.send(COMPLETION, learner.toString(), completion).get(20, TimeUnit.SECONDS);
        kafka.send(COMPLETION, learner.toString(), completion).get(20, TimeUnit.SECONDS);
        await().atMost(WAIT).untilAsserted(() -> {
            assertThat(service.get(enrollment.getId(), learner, false).status()).isEqualTo(EnrollmentStatus.COMPLETED);
            assertThat(processed.findByConsumerNameAndEventId(ContentCompletionProcessor.CONSUMER_NAME,
                    decoded.eventId())).isPresent();
        });
        var complete = event(enrollment.getId(), "EnrollmentCompleted");
        publication.publish(complete.getId());
        assertThat(json.readTree(read(EVENTS, learner.toString(), "EnrollmentCompleted").value())
                .path("payload").path("enrollmentId").asText()).isEqualTo(enrollment.getId().toString());

        UUID archiveId = UUID.randomUUID();
        replyIds.add(archiveId);
        String archive = json.writeValueAsString(Map.of("eventId", archiveId.toString(),
                "eventType", "CourseArchived", "schemaVersion", 1, "occurredAt", Instant.now().toString(),
                "traceId", "archive-trace", "payload", Map.of("courseId", course.toString())));
        kafka.send(COURSE_EVENTS, course.toString(), archive).get(20, TimeUnit.SECONDS);
        kafka.send(COURSE_EVENTS, course.toString(), archive).get(20, TimeUnit.SECONDS);
        await().atMost(WAIT).untilAsserted(() -> {
            assertThat(service.get(pending.enrollmentId(), pendingLearner, false).status()).isEqualTo(EnrollmentStatus.REJECTED);
            assertThat(processed.findByConsumerNameAndEventId(CourseLifecycleProcessor.CONSUMER_NAME, archiveId)).isPresent();
        });
        assertThat(service.get(enrollment.getId(), learner, false).status()).isEqualTo(EnrollmentStatus.COMPLETED);
        publication.publish(event(pending.enrollmentId(), "EnrollmentRejected").getId());
        assertThat(json.readTree(read(EVENTS, pendingLearner.toString(), "EnrollmentRejected").value())
                .path("payload").path("reason").asText()).isEqualTo("COURSE_ARCHIVED");

        String wrongKey = UUID.randomUUID().toString();
        kafka.send(COMPLETION, wrongKey, completion).get(20, TimeUnit.SECONDS);
        assertThat(read(COMPLETION + ".DLT", wrongKey, "").value()).isEqualTo(completion);
        kafka.send(COURSE_EVENTS, wrongKey, archive).get(20, TimeUnit.SECONDS);
        assertThat(read(COURSE_EVENTS + ".DLT", wrongKey, "CourseArchived").value()).isEqualTo(archive);
    }

    private void exercise(boolean valid) throws Exception {
        UUID learner = UUID.randomUUID(), course = UUID.randomUUID();
        learners.add(learner);
        courses.add(course);
        UUID enrollment = service.request(learner, course, "contract-trace").enrollmentId();
        var saga = sagas.findByEnrollmentId(enrollment).orElseThrow();

        // Relay the real committed enrollment request and validation command.
        for (String type : List.of("EnrollmentRequested", "ValidateCourse")) {
            var event = event(enrollment, type);
            publication.publish(event.getId());
            assertThat(outbox.findById(event.getId()).orElseThrow().getStatus()).isEqualTo(OutboxStatus.SENT);
        }

        // The external course service is deliberately simulated using the actual emitted command.
        var command = json.readTree(read(COMMANDS, enrollment.toString(), "ValidateCourse").value());
        var payload = command.path("payload");
        assertThat(payload.path("sagaId").asText()).isEqualTo(saga.getId().toString());
        assertThat(payload.path("courseId").asText()).isEqualTo(course.toString());
        assertThat(payload.path("learnerId").asText()).isEqualTo(learner.toString());

        UUID eventId = UUID.randomUUID();
        replyIds.add(eventId);
        Map<String, Object> reply = new HashMap<>();
        reply.put("sagaId", payload.path("sagaId").asText());
        reply.put("enrollmentId", payload.path("enrollmentId").asText());
        reply.put("courseId", payload.path("courseId").asText());
        if (!valid) reply.put("reason", "COURSE_NOT_PUBLISHED");
        String wire = json.writeValueAsString(Map.of("eventId", eventId.toString(),
                "eventType", valid ? "CourseValidated" : "CourseRejected", "schemaVersion", 1,
                "occurredAt", Instant.now().toString(), "traceId", "contract-trace", "payload", reply));

        kafka.send(REPLIES, enrollment.toString(), wire).get(20, TimeUnit.SECONDS);
        await().atMost(WAIT).untilAsserted(() -> {
            assertThat(service.get(enrollment, learner, false).status())
                    .isEqualTo(valid ? EnrollmentStatus.CONFIRMED : EnrollmentStatus.REJECTED);
            assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME, eventId)).isPresent();
        });
        assertThat(sagas.findById(saga.getId()).orElseThrow().getStatus())
                .isEqualTo(valid ? SagaStatus.COMPLETED : SagaStatus.COMPENSATED);
        String outcome = valid ? "EnrollmentConfirmed" : "EnrollmentRejected";
        publication.publish(event(enrollment, outcome).getId());
        var delivered = json.readTree(read(EVENTS, learner.toString(), outcome).value());
        assertThat(delivered.path("payload").path("enrollmentId").asText()).isEqualTo(enrollment.toString());
        assertThat(delivered.path("payload").path("courseId").asText()).isEqualTo(course.toString());
        if (!valid) {
            assertThat(delivered.path("payload").path("reason").asText()).isEqualTo("COURSE_NOT_PUBLISHED");
        }
    }

    private OutboxEvent event(UUID enrollment, String type) {
        return outbox.findAll().stream().filter(e -> e.getAggregateId().equals(enrollment)
                && e.getEventType().equals(type)).findFirst().orElseThrow();
    }

    private ConsumerRecord<String, String> read(String topic, String key, String type) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "course-stub-" + UUID.randomUUID(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ALLOW_AUTO_CREATE_TOPICS_CONFIG, false,
                ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 10000);
        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            List<TopicPartition> partitions = new ArrayList<>();
            for (int i = 0; i < PARTITIONS; i++) partitions.add(new TopicPartition(topic, i));
            consumer.assign(partitions);
            consumer.seekToBeginning(partitions);
            long until = System.nanoTime() + WAIT.toNanos();
            while (System.nanoTime() < until) {
                for (var record : consumer.poll(Duration.ofMillis(250))) {
                    if (key.equals(record.key()) && type.equals(json.readTree(record.value()).path("eventType").asText())) {
                        return record;
                    }
                }
            }
            throw new AssertionError("No matching event on " + topic);
        }
    }

    @AfterAll
    void shutdown() {
        try {
            if (listener != null) listener.stop();
            if (completionListener != null) completionListener.stop();
            if (lifecycleListener != null) lifecycleListener.stop();
            for (UUID replyId : replyIds) {
                jdbc.update("DELETE FROM processed_events WHERE event_id = ?", replyId.toString());
            }
            for (UUID learner : learners) {
                jdbc.update("DELETE FROM outbox WHERE created_by = ?", learner.toString());
                jdbc.update("DELETE FROM saga_state WHERE created_by = ?", learner.toString());
                jdbc.update("DELETE FROM enrollments WHERE learner_id = ?", learner.toString());
            }
            for (UUID course : courses) jdbc.update("DELETE FROM course_enrollment_gate WHERE id = ?", course.toString());
        } finally {
            if (admin != null) admin.close(Duration.ofSeconds(5));
            KAFKA.stop();
        }
    }
}
