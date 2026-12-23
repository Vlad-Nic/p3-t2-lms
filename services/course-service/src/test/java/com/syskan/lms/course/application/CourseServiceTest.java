package com.syskan.lms.course.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.CourseLevel;
import com.syskan.lms.course.domain.CourseNotReadyException;
import com.syskan.lms.course.domain.CourseStatus;
import com.syskan.lms.course.domain.InvalidStatusTransitionException;
import com.syskan.lms.course.domain.OutboxEvent;
import com.syskan.lms.course.domain.OutboxStatus;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import com.syskan.lms.course.infrastructure.OutboxEventRepository;
import com.syskan.lms.course.support.MySqlTestBase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// Integration tests for the service on real MySQL.
// This class is NOT @Transactional on purpose: each service call opens and closes its own
// transaction, exactly like a real request. So if the service returned an entity and something
// read the LAZY category afterwards, it would fail with LazyInitializationException.
// The service returns CourseResponse records built inside the transaction instead (review request).
@SpringBootTest
class CourseServiceTest extends MySqlTestBase {

    @Autowired
    private CourseService service;

    @Autowired
    private CourseRepository courses;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private OutboxEventRepository outbox;

    private UUID javaId;
    private final UUID trainerId = UUID.randomUUID();
    private final CourseActor admin = new CourseActor(UUID.randomUUID(), true);

    @BeforeEach
    void freshData() {
        // No rollback here, so clean up by hand. Courses first: they point at categories.
        outbox.deleteAll();
        courses.deleteAll();
        categories.deleteAll();
        javaId = categories.save(new Category("Java", null)).getId();
    }

    @Test
    void createReturnsADraftWithTheCategoryName() {
        CourseResponse created = service.createCourse(admin,
                new CreateCourseRequest("Intro", "Basics", javaId, trainerId, CourseLevel.BEGINNER));

        assertThat(created.id()).isNotNull();
        assertThat(created.status()).isEqualTo(CourseStatus.DRAFT);
        assertThat(created.categoryId()).isEqualTo(javaId);
        assertThat(created.categoryName()).isEqualTo("Java");
        assertThat(created.trainerId()).isEqualTo(trainerId);
        assertThat(created.level()).isEqualTo(CourseLevel.BEGINNER);
        assertThat(created.publishedAt()).isNull();
        assertThat(created.version()).isZero();
    }

    @Test
    void createWithoutCategoryIsAllowedForADraft() {
        CourseResponse created = service.createCourse(admin,
                new CreateCourseRequest("Intro", "Basics", null, null, null));

        assertThat(created.categoryId()).isNull();
        assertThat(created.categoryName()).isNull();
    }

    @Test
    void createWithUnknownCategoryIsRejected() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.createCourse(admin,
                new CreateCourseRequest("Intro", "Basics", unknown, trainerId, null)))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessageContaining(unknown.toString())
                .extracting("code").isEqualTo("CATEGORY_NOT_FOUND");
        assertThat(courses.count()).isZero();
    }

    @Test
    void getCourseReadsTheLazyCategoryInsideTheTransaction() {
        UUID id = createReadyDraft();

        // Called outside any test transaction: this would throw LazyInitializationException
        // if the service handed back the entity instead of a CourseResponse.
        CourseResponse found = service.getCourse(id);

        assertThat(found.categoryName()).isEqualTo("Java");
    }

    @Test
    void unknownCourseIsNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.getCourse(unknown))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessageContaining(unknown.toString())
                .extracting("code").isEqualTo("COURSE_NOT_FOUND");
    }

    @Test
    void publishSavesStatusAndPublishDate() {
        UUID id = createReadyDraft();

        CourseResponse published = service.publishCourse(admin, id);

        assertThat(published.status()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(published.publishedAt()).isNotNull();
        assertThat(published.version()).isEqualTo(1L);
        // Read again from MySQL: the change was really saved, along with the CoursePublished outbox row.
        assertThat(service.getCourse(id).status()).isEqualTo(CourseStatus.PUBLISHED);
        List<OutboxEvent> events = outbox.findByAggregateIdOrderByCreatedAtAsc(id);
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEventType()).isEqualTo("CoursePublished");
        assertThat(events.getFirst().getTopic()).isEqualTo("lms.course.events");
        assertThat(events.getFirst().getMessageKey()).isEqualTo(id);
        assertThat(events.getFirst().getStatus()).isEqualTo(OutboxStatus.NEW);
        assertThat(events.getFirst().getAggregateType()).isEqualTo("Course");
        assertThat(events.getFirst().getAggregateId()).isEqualTo(id);
        var envelope = tools.jackson.databind.json.JsonMapper.builder().build().readTree(events.getFirst().getPayload());
        assertThat(envelope.path("eventType").asText()).isEqualTo("CoursePublished");
        assertThat(envelope.path("schemaVersion").asInt()).isEqualTo(1);
    }

    @Test
    void publishIsRefusedWhenTheCourseIsNotReady() {
        UUID id = service.createCourse(admin, new CreateCourseRequest("Intro", "Basics", javaId, null, null)).id();

        assertThatThrownBy(() -> service.publishCourse(admin, id)).isInstanceOf(CourseNotReadyException.class);
        assertThat(service.getCourse(id).status()).isEqualTo(CourseStatus.DRAFT);
        assertThat(outbox.findByAggregateIdOrderByCreatedAtAsc(id)).isEmpty();
    }

    @Test
    void archiveAPublishedCourse() {
        UUID id = createReadyDraft();
        service.publishCourse(admin, id);

        CourseResponse archived;
        try (var ignored = org.slf4j.MDC.putCloseable("traceId", "trace-archive")) {
            archived = service.archiveCourse(admin, id);
        }

        assertThat(archived.status()).isEqualTo(CourseStatus.ARCHIVED);
        assertThat(service.getCourse(id).status()).isEqualTo(CourseStatus.ARCHIVED);
        assertThat(outbox.findByAggregateIdOrderByCreatedAtAsc(id))
                .extracting(OutboxEvent::getEventType)
                .containsExactly("CoursePublished", "CourseArchived");
    }

    @Test
    void archiveADraftIsRefused() {
        UUID id = createReadyDraft();

        assertThatThrownBy(() -> service.archiveCourse(admin, id)).isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(service.getCourse(id).status()).isEqualTo(CourseStatus.DRAFT);
    }

    @Test
    void publishAnUnknownCourseIsNotFound() {
        assertThatThrownBy(() -> service.publishCourse(admin, UUID.randomUUID()))
                .isInstanceOf(CourseNotFoundException.class);
    }

    private UUID createReadyDraft() {
        return service.createCourse(admin, new CreateCourseRequest("Intro", "Basics", javaId, trainerId, null)).id();
    }
}
