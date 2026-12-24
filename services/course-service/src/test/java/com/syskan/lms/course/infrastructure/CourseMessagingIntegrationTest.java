package com.syskan.lms.course.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.course.application.CourseActor;
import com.syskan.lms.course.application.CourseService;
import com.syskan.lms.course.application.CreateCourseRequest;
import com.syskan.lms.course.application.InvalidSagaMessageException;
import com.syskan.lms.course.application.ValidateCourseHandler;
import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.CourseLevel;
import com.syskan.lms.course.domain.OutboxStatus;
import com.syskan.lms.course.support.MySqlTestBase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// End-to-end integration tests on REAL MySQL 8.4 + REAL Apache Kafka (Testcontainers, P3-SAG-002 + P3-TST-003).
@SpringBootTest
class CourseMessagingIntegrationTest extends MySqlTestBase {
    private static final String COMMANDS_TOPIC = "lms.saga.enrollment.commands";
    private static final String COMMANDS_DLT = "lms.saga.enrollment.commands.DLT";
    private static final String REPLIES_TOPIC = "lms.saga.enrollment.replies";
    private static final String COURSE_EVENTS_TOPIC = "lms.course.events";

    private static final KafkaContainer KAFKA = new KafkaContainer(
            DockerImageName.parse("apache/kafka:4.0.0"))
            .withStartupAttempts(3);

    static {
        KAFKA.start();
    }

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.consumer.group-id", () -> "course-service-it-" + UUID.randomUUID());
        registry.add("lms.messaging.kafka.listener-enabled", () -> "true");
        registry.add("lms.messaging.outbox.poll-interval-ms", () -> "200");
    }

    @BeforeAll
    static void createTopics() throws Exception {
        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of(
                            new NewTopic(COMMANDS_TOPIC, 1, (short) 1),
                            new NewTopic(COMMANDS_DLT, 1, (short) 1),
                            new NewTopic(REPLIES_TOPIC, 1, (short) 1),
                            new NewTopic(COURSE_EVENTS_TOPIC, 1, (short) 1)))
                    .all().get(15, TimeUnit.SECONDS);
        }
    }

    @Autowired CourseService courseService;
    @Autowired OutboxRelay relay;
    @Autowired ValidateCourseHandler handler;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired CourseRepository courses;
    @Autowired CategoryRepository categories;
    @Autowired OutboxEventRepository outbox;
    @Autowired ProcessedEventRepository processedEvents;

    private final JsonMapper json = JsonMapper.builder().build();
    private UUID categoryId;
    private final UUID trainerId = UUID.randomUUID();
    private final CourseActor admin = new CourseActor(UUID.randomUUID(), true);

    @BeforeEach
    void clean() {
        outbox.deleteAll();
        processedEvents.deleteAll();
        courses.deleteAll();
        categories.deleteAll();
        categoryId = categories.save(new Category("Java", null)).getId();
    }

    @Test
    void scheduledOutboxRelayPublishesCoursePublishedEventToRealKafka() throws Exception {
        UUID courseId = courseService.createCourse(admin,
                new CreateCourseRequest("Kafka Course", "Real broker test", categoryId, trainerId, CourseLevel.BEGINNER)).id();
        courseService.publishCourse(admin, courseId);

        // No manual relay.publishPending() call and no ValidateCourse command:
        // OutboxSchedulingConfig polls on a fixed delay and ships CoursePublished automatically.
        ConsumerRecord<String, String> record = pollForKey(COURSE_EVENTS_TOPIC, courseId.toString());
        JsonNode envelope = json.readTree(record.value());
        assertThat(envelope.path("eventType").asText()).isEqualTo("CoursePublished");
        assertThat(envelope.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(envelope.path("payload").path("courseId").asText()).isEqualTo(courseId.toString());

        long deadline = System.currentTimeMillis() + 5_000;
        while (outbox.findByAggregateIdOrderByCreatedAtAsc(courseId).getFirst().getStatus() != OutboxStatus.SENT
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertThat(outbox.findByAggregateIdOrderByCreatedAtAsc(courseId).getFirst().getStatus())
                .isEqualTo(OutboxStatus.SENT);
    }

    @Test
    void validateCourseSagaRepliesValidatedOnceAndRejectsDraftOrMissingCourses() throws Exception {
        UUID publishedId = courseService.createCourse(admin,
                new CreateCourseRequest("Published", "Ready", categoryId, trainerId, CourseLevel.BEGINNER)).id();
        courseService.publishCourse(admin, publishedId);
        outbox.deleteAll();

        UUID draftId = courseService.createCourse(admin,
                new CreateCourseRequest("Draft", "Not ready", categoryId, trainerId, CourseLevel.BEGINNER)).id();

        // 1. Valid published course -> CourseValidated on lms.saga.enrollment.replies
        UUID eventId = UUID.randomUUID();
        UUID sagaId = UUID.randomUUID();
        UUID enrollmentId = UUID.randomUUID();
        String cmd = validateCommand(eventId, sagaId, enrollmentId, publishedId);
        kafka.send(COMMANDS_TOPIC, enrollmentId.toString(), cmd).get(10, TimeUnit.SECONDS);

        ConsumerRecord<String, String> reply = pollForKey(REPLIES_TOPIC, enrollmentId.toString());
        JsonNode validated = json.readTree(reply.value());
        assertThat(validated.path("eventType").asText()).isEqualTo("CourseValidated");
        assertThat(validated.path("payload").path("sagaId").asText()).isEqualTo(sagaId.toString());
        assertThat(validated.path("payload").path("enrollmentId").asText()).isEqualTo(enrollmentId.toString());
        assertThat(validated.path("payload").path("courseId").asText()).isEqualTo(publishedId.toString());

        // 2. Duplicate eventId -> idempotent, still only 1 outbox reply for this enrollment
        handler.handle(cmd, enrollmentId.toString());
        assertThat(outbox.findByAggregateIdOrderByCreatedAtAsc(enrollmentId)).hasSize(1);

        // 3. Draft course -> CourseRejected (COURSE_NOT_PUBLISHED)
        UUID draftEnrollment = UUID.randomUUID();
        kafka.send(COMMANDS_TOPIC, draftEnrollment.toString(),
                validateCommand(UUID.randomUUID(), UUID.randomUUID(), draftEnrollment, draftId)).get(10, TimeUnit.SECONDS);
        JsonNode draftReply = json.readTree(pollForKey(REPLIES_TOPIC, draftEnrollment.toString()).value());
        assertThat(draftReply.path("eventType").asText()).isEqualTo("CourseRejected");
        assertThat(draftReply.path("payload").path("reason").asText()).isEqualTo("COURSE_NOT_PUBLISHED");

        // 4. Unknown course -> CourseRejected (COURSE_NOT_FOUND)
        UUID missingEnrollment = UUID.randomUUID();
        kafka.send(COMMANDS_TOPIC, missingEnrollment.toString(),
                validateCommand(UUID.randomUUID(), UUID.randomUUID(), missingEnrollment, UUID.randomUUID())).get(10, TimeUnit.SECONDS);
        JsonNode missingReply = json.readTree(pollForKey(REPLIES_TOPIC, missingEnrollment.toString()).value());
        assertThat(missingReply.path("eventType").asText()).isEqualTo("CourseRejected");
        assertThat(missingReply.path("payload").path("reason").asText()).isEqualTo("COURSE_NOT_FOUND");
    }

    @Test
    void malformedWireMessageGoesToDeadLetterTopicAndInvalidContractsAreRejected() throws Exception {
        String badKey = UUID.randomUUID().toString();
        kafka.send(COMMANDS_TOPIC, badKey, "{not-valid-json").get(10, TimeUnit.SECONDS);

        ConsumerRecord<String, String> deadLetter = pollForKey(COMMANDS_DLT, badKey);
        assertThat(deadLetter.value()).isEqualTo("{not-valid-json");

        UUID enrollmentId = UUID.randomUUID();
        String valid = validateCommand(UUID.randomUUID(), UUID.randomUUID(), enrollmentId, UUID.randomUUID());
        assertThatThrownBy(() -> handler.handle(null, badKey)).isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("   ", badKey)).isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("[]", badKey)).isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("{\"schemaVersion\":2,\"eventType\":\"ValidateCourse\"}", badKey))
                .isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("{\"schemaVersion\":1,\"eventType\":\"Other\"}", badKey))
                .isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("{\"schemaVersion\":1,\"eventType\":\"ValidateCourse\",\"eventId\":\""
                + UUID.randomUUID() + "\",\"traceId\":\"t1\",\"payload\":\"not-obj\"}", badKey))
                .isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("{\"schemaVersion\":1,\"eventType\":\"ValidateCourse\",\"eventId\":\"bad-uuid\"}", badKey))
                .isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle("{\"schemaVersion\":1,\"eventType\":\"ValidateCourse\",\"eventId\":\""
                + UUID.randomUUID() + "\",\"traceId\":\"  \"}", badKey))
                .isInstanceOf(InvalidSagaMessageException.class);
        assertThatThrownBy(() -> handler.handle(valid, UUID.randomUUID().toString()))
                .isInstanceOf(InvalidSagaMessageException.class);
    }

    private String validateCommand(UUID eventId, UUID sagaId, UUID enrollmentId, UUID courseId) {
        return """
                {
                  "eventId": "%s",
                  "eventType": "ValidateCourse",
                  "schemaVersion": 1,
                  "occurredAt": "%s",
                  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
                  "payload": {
                    "sagaId": "%s",
                    "enrollmentId": "%s",
                    "courseId": "%s",
                    "learnerId": "%s"
                  }
                }
                """.formatted(eventId, Instant.now(), sagaId, enrollmentId, courseId, UUID.randomUUID());
    }

    private ConsumerRecord<String, String> pollForKey(String topic, String expectedKey) {
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "verify-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        try (Consumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 20_000;
            while (System.currentTimeMillis() < deadline) {
                ConsumerRecords<String, String> batch = consumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> record : batch) {
                    if (expectedKey.equals(record.key())) {
                        return record;
                    }
                }
            }
        }
        throw new AssertionError("Timed out waiting for key " + expectedKey + " on topic " + topic);
    }
}
