package com.syskan.lms.review.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.syskan.lms.review.infrastructure.EligibilityProjectionRepository;
import com.syskan.lms.review.support.MySqlTestBase;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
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

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EnrollmentCompletedKafkaIntegrationTest extends MySqlTestBase {

    private static final String TOPIC = EnrollmentEventDecoder.TOPIC;
    private static final String DLT = TOPIC + ".DLT";
    private static final int PARTITIONS = 3;
    private static final Duration TIMEOUT = Duration.ofSeconds(45);

    private static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.0.0"))
            .withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false");

    static {
        KAFKA.start();
    }

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.consumer.group-id", () -> "review-it-" + UUID.randomUUID());
        registry.add("lms.messaging.retry-delay-ms", () -> 100);
    }

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired KafkaListenerEndpointRegistry registry;
    @Autowired EligibilityProjectionRepository projections;
    @Autowired JdbcTemplate jdbc;

    private Admin admin;
    private MessageListenerContainer listener;

    @BeforeAll
    void createTopicsAndStartListener() throws Exception {
        admin = Admin.create(Map.of("bootstrap.servers", KAFKA.getBootstrapServers()));
        admin.createTopics(List.of(new NewTopic(TOPIC, PARTITIONS, (short) 1), new NewTopic(DLT, PARTITIONS, (short) 1)))
                .all().get(30, TimeUnit.SECONDS);
        listener = registry.getListenerContainer(EnrollmentEventListener.LISTENER_ID);
        assertThat(listener).isNotNull();
        assertThat(listener.isRunning()).isFalse();
        listener.start();
        await().atMost(TIMEOUT).until(() -> {
            var assigned = listener.getAssignedPartitions();
            return assigned != null && assigned.size() == PARTITIONS;
        });
    }

    @AfterAll
    void stopListener() {
        listener.stop();
        admin.close();
    }

    @Test
    void enrollmentCompletedCreatesEligibility() throws Exception {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID(), course = UUID.randomUUID();
        Instant completedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);

        send(learner, completed(UUID.randomUUID(), enrollment, learner, course, completedAt));

        await().atMost(TIMEOUT).until(() -> projections.existsByEnrollmentId(enrollment));
        var projection = projections.findByEnrollmentId(enrollment).orElseThrow();
        assertThat(projection.getLearnerId()).isEqualTo(learner);
        assertThat(projection.getCourseId()).isEqualTo(course);
        assertThat(projection.getCompletedAt()).isEqualTo(completedAt);
    }

    @Test
    void redeliveredEventIsProcessedOnce() throws Exception {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID(), eventId = UUID.randomUUID();
        String event = completed(eventId, enrollment, learner, UUID.randomUUID(), Instant.now());

        send(learner, event);
        send(learner, event);
        send(learner, completed(UUID.randomUUID(), enrollment, learner, UUID.randomUUID(), Instant.now()));

        await().atMost(TIMEOUT).until(() -> processedCount(eventId) == 1 && projections.existsByEnrollmentId(enrollment));
        Thread.sleep(2000);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM eligibility_projection WHERE enrollment_id = ?",
                Integer.class, enrollment.toString())).isEqualTo(1);
        assertThat(processedCount(eventId)).isEqualTo(1);
    }

    @Test
    void otherEventTypesAreIgnored() throws Exception {
        UUID learner = UUID.randomUUID(), enrollment = UUID.randomUUID(), marker = UUID.randomUUID();
        send(learner, completed(UUID.randomUUID(), enrollment, learner, UUID.randomUUID(), Instant.now())
                .replace("EnrollmentCompleted", "EnrollmentConfirmed"));
        send(learner, completed(UUID.randomUUID(), marker, learner, UUID.randomUUID(), Instant.now()));

        await().atMost(TIMEOUT).until(() -> projections.existsByEnrollmentId(marker));
        assertThat(projections.existsByEnrollmentId(enrollment)).isFalse();
    }

    @Test
    void invalidEventGoesToDeadLetterTopic() throws Exception {
        UUID learner = UUID.randomUUID();
        String bad = "{\"eventId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"EnrollmentCompleted\","
                + "\"schemaVersion\":1,\"payload\":{\"learnerId\":\"" + learner + "\"}}";

        send(learner, bad);

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(DLT));
            ConsumerRecord<String, String> dead = await().atMost(TIMEOUT).until(
                    () -> find(consumer, bad), found -> found != null);
            assertThat(dead.key()).isEqualTo(learner.toString());
            assertThat(List.of(header(dead, "kafka_dlt-exception-fqcn"), header(dead, "kafka_dlt-exception-cause-fqcn")))
                    .contains(InvalidEventException.class.getName());
        }
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        var header = record.headers().lastHeader(name);
        return header == null ? "" : new String(header.value());
    }

    private static ConsumerRecord<String, String> find(KafkaConsumer<String, String> consumer, String value) {
        for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
            if (value.equals(record.value())) {
                return record;
            }
        }
        return null;
    }

    private int processedCount(UUID eventId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM processed_events WHERE event_id = ? AND consumer = ?",
                Integer.class, eventId.toString(), EligibilityProjector.CONSUMER);
    }

    private void send(UUID learner, String value) throws Exception {
        kafka.send(TOPIC, learner.toString(), value).get(10, TimeUnit.SECONDS);
    }

    private static String completed(UUID eventId, UUID enrollment, UUID learner, UUID course, Instant completedAt) {
        return "{\"eventId\":\"" + eventId + "\",\"eventType\":\"EnrollmentCompleted\",\"schemaVersion\":1,"
                + "\"occurredAt\":\"" + Instant.now() + "\",\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\","
                + "\"payload\":{\"enrollmentId\":\"" + enrollment + "\",\"learnerId\":\"" + learner
                + "\",\"courseId\":\"" + course + "\",\"completedAt\":\"" + completedAt + "\"}}";
    }
}
