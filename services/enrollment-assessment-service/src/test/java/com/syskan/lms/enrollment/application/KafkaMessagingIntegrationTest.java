package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.domain.Enrollment;
import com.syskan.lms.enrollment.domain.OutboxEvent;
import com.syskan.lms.enrollment.domain.OutboxStatus;
import com.syskan.lms.enrollment.infrastructure.CourseReplyDecoder;
import com.syskan.lms.enrollment.infrastructure.EnrollmentRepository;
import com.syskan.lms.enrollment.infrastructure.OutboxRepository;
import com.syskan.lms.enrollment.infrastructure.ProcessedEventRepository;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Actual Kafka and MySQL; no mocked producer, listener, or error handler. */
@SpringBootTest
@Import(KafkaMessagingIntegrationTest.HandlerConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class KafkaMessagingIntegrationTest extends MySqlTestBase {
    private static final String REPLIES = CourseReplyDecoder.TOPIC;
    private static final String DLT = REPLIES + ".DLT";
    private static final String PUBLISHED = "lms.enrollment.events";
    private static final String REJECTED_PUBLICATION = "lms.test.outbox-rejected";
    private static final String GROUP = "enrollment-kafka-it-" + UUID.randomUUID();
    private static final int PARTITIONS = 3;
    private static final Duration TIMEOUT = Duration.ofSeconds(45);
    private static final String TRACE = "4bf92f3577b34da6a3ce929d0e0e4736";

    // Same suite-level lifecycle as MySqlTestBase; Ryuk cleans up the broker.
    private static final KafkaContainer KAFKA = new KafkaContainer(
            DockerImageName.parse("apache/kafka:4.0.0"))
            .withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false")
            .withStartupAttempts(3);

    static {
        KAFKA.start();
    }

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.consumer.group-id", () -> GROUP);
        registry.add("lms.messaging.retry-delay-ms", () -> 100);
        registry.add("lms.outbox.max-attempts", () -> 2);
        registry.add("lms.outbox.retry-delay-ms", () -> 1000);
        // MySqlTestBase keeps both production background mechanisms disabled.
    }

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KafkaListenerEndpointRegistry registry;
    @Autowired OutboxWriter writer;
    @Autowired OutboxRepository outbox;
    @Autowired OutboxPublicationService publication;
    @Autowired ProcessedEventRepository processed;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JdbcTemplate jdbc;
    @Autowired TestReplyHandler handler;

    private final JsonMapper json = JsonMapper.builder().build();
    private final Set<UUID> outboxIds = new HashSet<>();
    private final Set<UUID> replyIds = new HashSet<>();
    private final Set<UUID> fixtureLearners = new HashSet<>();
    private Admin admin;
    private MessageListenerContainer listener;

    @BeforeAll
    void provisionTopicsAndStartRealListener() throws Exception {
        admin = Admin.create(Map.of("bootstrap.servers", KAFKA.getBootstrapServers()));
        admin.createTopics(List.of(
                topic(PUBLISHED), topic(REPLIES), topic(DLT),
                topic(REJECTED_PUBLICATION).configs(Map.of("max.message.bytes", "1024"))
        )).all().get(30, TimeUnit.SECONDS);

        listener = registry.getListenerContainer("enrollment-course-replies");
        assertThat(listener).isNotNull();
        assertThat(listener.isRunning()).isFalse();
        listener.start();
        await().atMost(TIMEOUT).until(() -> {
            var assigned = listener.getAssignedPartitions();
            return assigned != null && assigned.size() == PARTITIONS;
        });
    }

    @Test
    void concurrentRelaysPublishOneRealRecordAndPersistSentStatus() throws Exception {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID();
        UUID eventId = new TransactionTemplate(transactionManager).execute(tx -> writer.append(
                learner, "ENROLLMENT", enrollment, MessagingEventType.ENROLLMENT_REQUESTED, TRACE,
                Map.of("enrollmentId", enrollment, "learnerId", learner,
                        "courseId", UUID.randomUUID())).getId());
        outboxIds.add(eventId);

        OutboxEvent original = outbox.findById(eventId).orElseThrow();
        assertThat(original.getStatus()).isEqualTo(OutboxStatus.NEW);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = pool.submit(() -> publication.publish(eventId));
            Future<?> second = pool.submit(() -> publication.publish(eventId));
            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }

        OutboxEvent sent = outbox.findById(eventId).orElseThrow();
        assertThat(sent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(sent.getPublishedAt()).isNotNull();
        assertThat(sent.getRetryCount()).isZero();

        ConsumerRecord<String, String> received = readRecord(PUBLISHED, learner.toString());
        assertThat(received.value()).isEqualTo(original.getPayload());
        assertThat(json.readTree(received.value()).get("eventId").asText()).isEqualTo(eventId.toString());
        assertThat(totalRecords(PUBLISHED)).isEqualTo(1L);
    }

    @Test
    void realBrokerRejectionEventuallyMarksOutboxFailed() throws Exception {
        UUID id = UUID.randomUUID(), actor = UUID.randomUUID();
        outboxIds.add(id);
        // Real broker rejects this message because its topic limit is 1024 bytes.
        // The payload is valid JSON and below the producer's normal request-size limit.
        String payload = json.writeValueAsString(Map.of("eventId", id.toString(), "data", "x".repeat(8192)));
        outbox.saveAndFlush(new OutboxEvent(id, actor, "ENROLLMENT", UUID.randomUUID(),
                "EnrollmentRequested", REJECTED_PUBLICATION, actor, payload, Instant.now()));

        publication.publish(id);
        OutboxEvent retry = outbox.findById(id).orElseThrow();
        assertThat(retry.getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(retry.getRetryCount()).isEqualTo(1);
        assertThat(retry.getPublishedAt()).isNull();

        jdbc.update("UPDATE outbox SET next_attempt_at = UTC_TIMESTAMP(6) - INTERVAL 1 SECOND WHERE id = ?",
                id.toString());
        publication.publish(id);
        OutboxEvent failed = outbox.findById(id).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(failed.getRetryCount()).isEqualTo(2);
        assertThat(failed.getPayload()).isEqualTo(retry.getPayload());
        assertThat(failed.getPublishedAt()).isNull();
        assertThat(totalRecords(REJECTED_PUBLICATION)).isZero();
    }

    @Test
    void repeatedReplyCommitsOffsetButBusinessOperationRunsOnce() throws Exception {
        Fixture f = fixture("CourseValidated", 0);
        send(f);
        RecordMetadata second = send(f);
        awaitCommitted(second);

        assertThat(handler.attempts(f.eventId())).isEqualTo(1);
        assertThat(businessRows(f)).isEqualTo(1);
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME, f.eventId()))
                .isPresent();
    }

    @Test
    void simulatedDeadlockRedeliversIntoFreshTransactionAndThenCommits() throws Exception {
        Fixture f = fixture("CourseRejected", 1);
        RecordMetadata sent = send(f);
        awaitCommitted(sent);

        assertThat(handler.attempts(f.eventId())).isEqualTo(2);
        // First attempt writes before throwing; its row and claim must be rolled back.
        assertThat(businessRows(f)).isEqualTo(1);
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME, f.eventId()))
                .isPresent();
    }

    @Test
    void fourFailedAttemptsRecoverToSamePartitionDltWithoutClaimOrBusinessRow() throws Exception {
        Fixture f = fixture("CourseValidated", 4);
        RecordMetadata sent = send(f);
        ConsumerRecord<String, String> recovered = readRecord(DLT, f.key().toString());
        assertThat(recovered.partition()).isEqualTo(sent.partition());
        assertThat(recovered.value()).isEqualTo(f.value());
        awaitCommitted(sent);

        assertThat(handler.attempts(f.eventId())).isEqualTo(4);
        assertNoBusinessEffects(f);
    }

    @Test
    void malformedSchemaGoesDirectlyToDltWithoutInvokingHandler() throws Exception {
        Fixture f = fixture("CourseValidated", 0);
        String invalid = f.value().replace("\"schemaVersion\":1", "\"schemaVersion\":2");
        assertThat(invalid).isNotEqualTo(f.value());
        RecordMetadata sent = kafka.send(REPLIES, f.key().toString(), invalid)
                .get(20, TimeUnit.SECONDS).getRecordMetadata();

        ConsumerRecord<String, String> recovered = readRecord(DLT, f.key().toString());
        assertThat(recovered.partition()).isEqualTo(sent.partition());
        assertThat(recovered.value()).isEqualTo(invalid);
        awaitCommitted(sent);

        assertThat(handler.attempts(f.eventId())).isZero();
        assertNoBusinessEffects(f);
    }

    private void assertNoBusinessEffects(Fixture f) {
        assertThat(businessRows(f)).isZero();
        assertThat(processed.findByConsumerNameAndEventId(CourseReplyProcessor.CONSUMER_NAME, f.eventId()))
                .isEmpty();
    }

    private int businessRows(Fixture f) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM enrollments WHERE learner_id = ? AND course_id = ?",
                Integer.class, f.key().toString(), f.course().toString());
    }

    private RecordMetadata send(Fixture f) throws Exception {
        return kafka.send(REPLIES, f.key().toString(), f.value())
                .get(20, TimeUnit.SECONDS).getRecordMetadata();
    }

    private void awaitCommitted(RecordMetadata sent) {
        TopicPartition partition = new TopicPartition(sent.topic(), sent.partition());
        await().atMost(TIMEOUT).pollInterval(Duration.ofMillis(200)).untilAsserted(() -> {
            var offsets = admin.listConsumerGroupOffsets(GROUP)
                    .partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS);
            var committed = offsets.get(partition);
            assertThat(committed).isNotNull();
            assertThat(committed.offset()).isGreaterThanOrEqualTo(sent.offset() + 1);
        });
    }

    private ConsumerRecord<String, String> readRecord(String topic, String key) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-reader-" + UUID.randomUUID(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ALLOW_AUTO_CREATE_TOPICS_CONFIG, false,
                ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 10000);
        try (var reader = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            List<TopicPartition> partitions = partitions(topic);
            reader.assign(partitions);
            reader.seekToBeginning(partitions);
            long deadline = System.nanoTime() + TIMEOUT.toNanos();
            while (System.nanoTime() < deadline) {
                for (var record : reader.poll(Duration.ofMillis(250))) {
                    if (key.equals(record.key())) {
                        return record;
                    }
                }
            }
            throw new AssertionError("No record for expected key on " + topic + ": " + key);
        }
    }

    private long totalRecords(String topic) throws Exception {
        Map<TopicPartition, OffsetSpec> requests = new HashMap<>();
        partitions(topic).forEach(partition -> requests.put(partition, OffsetSpec.latest()));
        return admin.listOffsets(requests).all().get(10, TimeUnit.SECONDS).values()
                .stream().mapToLong(info -> info.offset()).sum();
    }

    private static List<TopicPartition> partitions(String topic) {
        List<TopicPartition> partitions = new ArrayList<>();
        for (int i = 0; i < PARTITIONS; i++) {
            partitions.add(new TopicPartition(topic, i));
        }
        return partitions;
    }

    private static NewTopic topic(String name) {
        return new NewTopic(name, PARTITIONS, (short) 1);
    }

    private Fixture fixture(String type, int failures) {
        UUID id = UUID.randomUUID(), key = UUID.randomUUID(), course = UUID.randomUUID();
        replyIds.add(id);
        fixtureLearners.add(key);
        handler.failFirst(id, failures);
        var payload = new HashMap<String, Object>();
        payload.put("sagaId", UUID.randomUUID().toString());
        payload.put("enrollmentId", key.toString());
        payload.put("courseId", course.toString());
        if ("CourseRejected".equals(type)) {
            payload.put("reason", "COURSE_NOT_PUBLISHED");
        }
        String value = json.writeValueAsString(Map.of(
                "eventId", id.toString(), "eventType", type, "schemaVersion", 1,
                "occurredAt", Instant.now().toString(), "traceId", TRACE, "payload", payload));
        return new Fixture(id, key, course, value);
    }

    @AfterAll
    void stopListenerAndCleanUpOnlyTestRows() {
        try {
            if (listener != null) {
                listener.stop();
            }
            for (UUID id : replyIds) {
                jdbc.update("DELETE FROM processed_events WHERE event_id = ?", id.toString());
            }
            for (UUID learner : fixtureLearners) {
                jdbc.update("DELETE FROM enrollments WHERE learner_id = ?", learner.toString());
            }
            for (UUID id : outboxIds) {
                jdbc.update("DELETE FROM outbox WHERE id = ?", id.toString());
            }
        } finally {
            if (admin != null) {
                admin.close(Duration.ofSeconds(5));
            }
        }
    }

    record Fixture(UUID eventId, UUID key, UUID course, String value) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class HandlerConfiguration {
        @Bean
        @Primary
        TestReplyHandler testReplyHandler(EnrollmentRepository enrollments) {
            return new TestReplyHandler(enrollments);
        }
    }

    /** Test-only saga port implementation: write a local row, optionally fail before commit. */
    static class TestReplyHandler implements CourseReplyHandler {
        private final EnrollmentRepository enrollments;
        private final Map<UUID, Integer> failFirst = new ConcurrentHashMap<>();
        private final Map<UUID, AtomicInteger> attempts = new ConcurrentHashMap<>();

        TestReplyHandler(EnrollmentRepository enrollments) {
            this.enrollments = enrollments;
        }

        void failFirst(UUID id, int count) {
            failFirst.put(id, count);
        }

        int attempts(UUID id) {
            var count = attempts.get(id);
            return count == null ? 0 : count.get();
        }

        @Override
        public void handle(CourseValidationReply reply) {
            int count = attempts.computeIfAbsent(reply.eventId(), id -> new AtomicInteger()).incrementAndGet();
            // A test fixture uses the reply's enrollment ID as an isolated learner ID.
            enrollments.saveAndFlush(new Enrollment(reply.enrollmentId(), reply.courseId(), Instant.now()));
            if (count <= failFirst.getOrDefault(reply.eventId(), 0)) {
                throw new DeadlockLoserDataAccessException("simulated transactional deadlock", null);
            }
        }
    }
}
