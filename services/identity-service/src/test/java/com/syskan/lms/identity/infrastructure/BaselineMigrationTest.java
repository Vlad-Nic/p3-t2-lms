package com.syskan.lms.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.identity.support.MySqlTestBase;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

// TDD: written before V1__baseline.sql. Each test checks one rule of identity_db on real MySQL.
// @Transactional = every test is rolled back, so tests never see each other's rows.
@SpringBootTest
@Transactional
class BaselineMigrationTest extends MySqlTestBase {

    private static final String LEARNER_ROLE_ID = "00000000-0000-0000-0000-000000000003";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void flywayAppliedVersion1() {
        // Checks that V1 ran, not that it is the latest, so this keeps passing after V2.
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void everyTableHasTheCommonColumnsAndChar36Ids() {
        for (String table : List.of("roles", "users", "user_roles", "refresh_tokens", "audit_log")) {
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = ?
                    AND column_name IN ('id', 'created_at', 'updated_at', 'created_by', 'version')
                    """, Integer.class, table)).as(table).isEqualTo(5);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = ?
                    AND column_name = 'id' AND data_type = 'char' AND character_maximum_length = 36
                    """, Integer.class, table)).as(table).isEqualTo(1);
        }
    }

    @Test
    void theThreeRolesAreSeededWithFixedIds() {
        assertThat(jdbc.queryForList("SELECT name FROM roles ORDER BY id", String.class))
                .containsExactly("ADMIN", "TRAINER", "LEARNER");
        assertThat(jdbc.queryForObject("SELECT name FROM roles WHERE id = ?", String.class, LEARNER_ROLE_ID))
                .isEqualTo("LEARNER");
    }

    @Test
    void unknownRoleNameIsRejected() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO roles (id, name) VALUES (?, 'OWNER')", uuid()))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void newUserGetsDefaults() {
        String id = insertUser("ana@example.com");

        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT failed_login_attempts FROM users WHERE id = ?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT version FROM users WHERE id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT created_by FROM users WHERE id = ?", String.class, id)).isEqualTo("system");
    }

    @Test
    void emailIsUnique() {
        insertUser("ana@example.com");

        assertThatThrownBy(() -> insertUser("ana@example.com")).isInstanceOf(DataAccessException.class);
    }

    @Test
    void unknownStatusIsRejected() {
        String id = insertUser("ana@example.com");

        assertThatThrownBy(() -> jdbc.update("UPDATE users SET status = 'BANNED' WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void negativeFailedLoginCountIsRejected() {
        String id = insertUser("ana@example.com");

        assertThatThrownBy(() -> jdbc.update("UPDATE users SET failed_login_attempts = -1 WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void aUserHasEachRoleAtMostOnce() {
        String user = insertUser("ana@example.com");
        insertUserRole(user, LEARNER_ROLE_ID);

        assertThatThrownBy(() -> insertUserRole(user, LEARNER_ROLE_ID)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void userRoleNeedsAnExistingUserAndRole() {
        String user = insertUser("ana@example.com");

        assertThatThrownBy(() -> insertUserRole(uuid(), LEARNER_ROLE_ID)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> insertUserRole(user, uuid())).isInstanceOf(DataAccessException.class);
    }

    @Test
    void refreshTokenHashIsUniqueAndNeedsAUser() {
        String user = insertUser("ana@example.com");
        String hash = "a".repeat(64);
        insertRefreshToken(user, hash);

        assertThatThrownBy(() -> insertRefreshToken(user, hash)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> insertRefreshToken(uuid(), "b".repeat(64))).isInstanceOf(DataAccessException.class);
    }

    @Test
    void auditLogKeepsRowsForUsersThatDoNotExistAndChecksTheAction() {
        // No foreign keys on purpose: audit history must outlive what it mentions.
        jdbc.update("INSERT INTO audit_log (id, action, actor_id, target_user_id, old_value, new_value) "
                + "VALUES (?, 'STATUS_CHANGED', ?, ?, 'ACTIVE', 'INACTIVE')", uuid(), uuid(), uuid());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log", Integer.class)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO audit_log (id, action, actor_id, target_user_id) VALUES (?, 'LOGGED_IN', ?, ?)",
                uuid(), uuid(), uuid()))
                .isInstanceOf(DataAccessException.class);
    }

    // ----- helpers -----

    private String insertUser(String email) {
        String id = uuid();
        jdbc.update("INSERT INTO users (id, email, password_hash, first_name, last_name) VALUES (?, ?, 'hash', 'Ana', 'Lima')",
                id, email);
        return id;
    }

    private void insertUserRole(String userId, String roleId) {
        jdbc.update("INSERT INTO user_roles (id, user_id, role_id) VALUES (?, ?, ?)", uuid(), userId, roleId);
    }

    private void insertRefreshToken(String userId, String hash) {
        jdbc.update("INSERT INTO refresh_tokens (id, user_id, token_hash, family_id, expires_at) VALUES (?, ?, ?, ?, ?)",
                uuid(), userId, hash, uuid(), Timestamp.from(Instant.now().plusSeconds(3600)));
    }

    private static String uuid() {
        return UUID.randomUUID().toString();
    }
}
