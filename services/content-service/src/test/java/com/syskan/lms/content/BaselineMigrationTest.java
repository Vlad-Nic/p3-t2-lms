package com.syskan.lms.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.springframework.test.context.ActiveProfiles;
import com.syskan.lms.content.infrastructure.EnrollmentClient;
import com.syskan.lms.content.infrastructure.CourseClient;

import com.syskan.lms.content.ContentServiceApplication;

import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(classes = ContentServiceApplication.class)
@ActiveProfiles("test")
class BaselineMigrationTest extends MySqlTestBase {

    @Autowired
    private JdbcTemplate jdbc;
    
    @MockitoBean
    private KafkaTemplate<String, Object> kafkaTemplate;
    
    @MockitoBean
    private EnrollmentClient enrollmentClient;
    
    @MockitoBean
    private CourseClient courseClient;

    @BeforeEach
    void emptyTables() {

        jdbc.update("DELETE FROM learner_progress");
        jdbc.update("DELETE FROM learning_resource");
        jdbc.update("DELETE FROM lesson");
        jdbc.update("DELETE FROM course_module");
        jdbc.update("DELETE FROM course_ref");
    }

    @Test
    void flywayAppliedVersion1() {

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history "
                + "WHERE version = '1' "
                + "AND script = 'V1__baseline.sql' "
                + "AND success = 1",
                Integer.class
        );

        assertThat(count).isEqualTo(1);
    }

    @Test
    void uuidColumnsUseChar36() {

        Integer length = jdbc.queryForObject(
                "SELECT character_maximum_length "
                + "FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() "
                + "AND table_name = 'learner_progress' "
                + "AND column_name = 'id'",
                Integer.class
        );

        assertThat(length).isEqualTo(36);
    }

    @Test
    void moduleGetsCommonColumnDefaults() {

        String courseId = insertCourseRef();
        String moduleId = insertModule(courseId, 1);

        assertThat(jdbc.queryForObject(
                "SELECT version FROM course_module WHERE id = ?",
                Long.class,
                moduleId
        )).isZero();

        UUID expectedCreatedBy = UUID.fromString(
        	    "00000000-0000-0000-0000-000000000001"
        	);

        	assertThat(jdbc.queryForObject(
        	    "SELECT created_by FROM course_module WHERE id = ?",
        	    String.class,
        	    moduleId
        	)).isEqualTo(expectedCreatedBy.toString());

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM course_module "
                + "WHERE id = ? AND created_at IS NOT NULL "
                + "AND updated_at IS NOT NULL",
                Integer.class,
                moduleId
        )).isEqualTo(1);
    }

    @Test
    void moduleRequiresExistingCourseReference() {

        String unknownCourse = UUID.randomUUID().toString();

        assertThatThrownBy(
                () -> insertModule(unknownCourse, 1)
        ).isInstanceOf(DataAccessException.class);
    }

    @Test
    void modulePositionMustBeUniqueWithinCourse() {

        String courseId = insertCourseRef();

        insertModule(courseId, 1);

        assertThatThrownBy(
                () -> insertModule(courseId, 1)
        ).isInstanceOf(DataAccessException.class);
    }

    @Test
    void lessonPositionMustBeUniqueWithinModule() {

        String courseId = insertCourseRef();
        String moduleId = insertModule(courseId, 1);

        insertLesson(moduleId, 1);

        assertThatThrownBy(
                () -> insertLesson(moduleId, 1)
        ).isInstanceOf(DataAccessException.class);
    }

    @Test
    void learnerProgressMustBeUniquePerLesson() {

        String courseId = insertCourseRef();
        String moduleId = insertModule(courseId, 1);
        String lessonId = insertLesson(moduleId, 1);

        String learnerId = UUID.randomUUID().toString();

        insertProgress(learnerId, lessonId, "IN_PROGRESS", 50);

        assertThatThrownBy(
                () -> insertProgress(
                        learnerId,
                        lessonId,
                        "IN_PROGRESS",
                        50
                )
        ).isInstanceOf(DataAccessException.class);
    }

    @Test
    void learnerIdDoesNotRequireIdentityForeignKey() {

        String courseId = insertCourseRef();
        String moduleId = insertModule(courseId, 1);
        String lessonId = insertLesson(moduleId, 1);

        // This learner exists only as a UUID reference.
        // No identity-service database lookup is performed.
        String learnerId = UUID.randomUUID().toString();

        String progressId = insertProgress(
                learnerId,
                lessonId,
                "IN_PROGRESS",
                25
        );

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM learner_progress WHERE id = ?",
                Integer.class,
                progressId
        )).isEqualTo(1);
    }

    @Test
    void progressPercentMustBeBetweenZeroAndOneHundred() {

        String courseId = insertCourseRef();
        String moduleId = insertModule(courseId, 1);
        String lessonId = insertLesson(moduleId, 1);

        assertThatThrownBy(
                () -> insertProgress(
                        UUID.randomUUID().toString(),
                        lessonId,
                        "IN_PROGRESS",
                        150
                )
        ).isInstanceOf(DataAccessException.class);
    }

    @Test
    void progressStatusMustBeValid() {

        String courseId = insertCourseRef();
        String moduleId = insertModule(courseId, 1);
        String lessonId = insertLesson(moduleId, 1);

        assertThatThrownBy(
                () -> insertProgress(
                        UUID.randomUUID().toString(),
                        lessonId,
                        "INVALID",
                        50
                )
        ).isInstanceOf(DataAccessException.class);
    }

    // =========================================================
    // HELPERS
    // =========================================================

    private String insertCourseRef() {

        String id = UUID.randomUUID().toString();

        String createdBy = UUID.randomUUID().toString();

        jdbc.update(
                "INSERT INTO course_ref "
                + "(course_id, status, synced_at, created_by) "
                + "VALUES (?, 'PUBLISHED', CURRENT_TIMESTAMP(6), ?)",
                id,
                createdBy
        );

        return id;

    }

    private String insertModule(String courseId, int position) {
        String id = UUID.randomUUID().toString();

        String createdBy = "00000000-0000-0000-0000-000000000001";

        jdbc.update(
            "INSERT INTO course_module "
            + "(id, course_id, title, position, created_by) "
            + "VALUES (?, ?, ?, ?, ?)",
            id,
            courseId,
            "Test Module",
            position,
            createdBy
        );

        return id;
    }

    private String insertLesson(String moduleId, int position) {

        String id = UUID.randomUUID().toString();

        jdbc.update(
                "INSERT INTO lesson "
                + "(id, module_id, title, position) "
                + "VALUES (?, ?, ?, ?)",
                id,
                moduleId,
                "Test Lesson",
                position
        );

        return id;
    }

    private String insertProgress(
            String learnerId,
            String lessonId,
            String status,
            int percent
    ) {

        String id = UUID.randomUUID().toString();

        jdbc.update(
                "INSERT INTO learner_progress "
                + "(id, learner_id, lesson_id, status, progress_percent) "
                + "VALUES (?, ?, ?, ?, ?)",
                id,
                learnerId,
                lessonId,
                status,
                percent
        );

        return id;
    }
}