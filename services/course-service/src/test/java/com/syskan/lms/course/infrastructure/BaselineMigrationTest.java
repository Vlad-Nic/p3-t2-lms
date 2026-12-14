package com.syskan.lms.course.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.course.support.MySqlTestBase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

// TDD: written BEFORE V1__baseline.sql. Each test checks one rule of course_db
// (design §4.2 and the team's database decisions) on a real MySQL.
@SpringBootTest
class BaselineMigrationTest extends MySqlTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        // Start every test with empty tables. Delete courses first: they point at categories.
        jdbc.update("DELETE FROM courses");
        jdbc.update("DELETE FROM categories");
    }

    @Test
    void flywayAppliedVersion1() {
        // Checks that V1 ran successfully, not that V1 is the LATEST version,
        // so this test keeps passing when V2, V3... are added (review fix).
        Integer appliedV1 = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1",
                Integer.class);
        assertThat(appliedV1).isEqualTo(1);
    }

    @Test
    void categoryGetsCommonColumnDefaults() {
        String id = insertCategory("Java");

        // Common columns on every table (design §4.2): created_at, updated_at, created_by, version.
        assertThat(jdbc.queryForObject("SELECT version FROM categories WHERE id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT created_by FROM categories WHERE id = ?", String.class, id))
                .isEqualTo("system");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM categories WHERE id = ? AND created_at IS NOT NULL AND updated_at IS NOT NULL",
                Integer.class, id)).isEqualTo(1);
    }

    @Test
    void categoryNameMustBeUnique() {
        insertCategory("Java");

        assertThatThrownBy(() -> insertCategory("Java")).isInstanceOf(DataAccessException.class);
    }

    @Test
    void courseIsSavedWithUuidAndDraftStatus() {
        String categoryId = insertCategory("Cloud");
        String courseId = insertCourse(categoryId, UUID.randomUUID().toString(), "DRAFT");

        // The id is a UUID string (36 characters), not a number.
        assertThat(UUID.fromString(courseId)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT status FROM courses WHERE id = ?", String.class, courseId))
                .isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("SELECT version FROM courses WHERE id = ?", Long.class, courseId)).isZero();
    }

    @Test
    void trainerIdHasNoForeignKeyToAnotherService() {
        // The trainer lives in identity-service's database. course_db only stores the UUID,
        // so any UUID is accepted here (no cross-service foreign key).
        String categoryId = insertCategory("Data");

        String courseId = insertCourse(categoryId, UUID.randomUUID().toString(), "DRAFT");

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM courses WHERE id = ?", Integer.class, courseId))
                .isEqualTo(1);
    }

    @Test
    void courseCategoryMustExist() {
        // categories is in the SAME database, so this foreign key is allowed and enforced.
        String unknownCategory = UUID.randomUUID().toString();

        assertThatThrownBy(() -> insertCourse(unknownCategory, UUID.randomUUID().toString(), "DRAFT"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void courseStatusMustBeKnown() {
        String categoryId = insertCategory("Security");

        assertThatThrownBy(() -> insertCourse(categoryId, UUID.randomUUID().toString(), "DELETED"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void courseLevelMustBeKnown() {
        String categoryId = insertCategory("Testing");
        String courseId = insertCourse(categoryId, UUID.randomUUID().toString(), "DRAFT");

        assertThatThrownBy(() -> jdbc.update("UPDATE courses SET level = 'EXPERT' WHERE id = ?", courseId))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void searchIndexOnStatusAndCategoryExists() {
        // P3-CS-002: the catalogue filters by status and category, so they share one index.
        Integer columns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'courses' "
                        + "AND index_name = 'idx_courses_status_category'",
                Integer.class);
        assertThat(columns).isEqualTo(2);
    }

    // ----- helpers -----

    private String insertCategory(String name) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO categories (id, name) VALUES (?, ?)", id, name);
        return id;
    }

    private String insertCourse(String categoryId, String trainerId, String status) {
        String id = UUID.randomUUID().toString();
        jdbc.update(
                "INSERT INTO courses (id, trainer_id, category_id, title, description, status) VALUES (?, ?, ?, ?, ?, ?)",
                id, trainerId, categoryId, "Intro", "A short course", status);
        return id;
    }
}
