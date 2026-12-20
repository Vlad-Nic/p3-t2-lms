package com.syskan.lms.identity.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.identity.application.AuthService;
import com.syskan.lms.identity.application.LoginRequest;
import com.syskan.lms.identity.support.MySqlTestBase;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

// The dev seed creates exactly the agreed users, with the agreed ids and roles, and their
// password really works for login. Running it twice changes nothing.
@SpringBootTest(properties = {
        "identity.dev-seed.enabled=true",
        "identity.dev-seed.password=Seed-pass-123"})
class DevSeedRunnerTest extends MySqlTestBase {

    private static final String PASSWORD = "Seed-pass-123";

    @Autowired
    private DevSeedRunner seed;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private AuthService auth;

    @Autowired
    private JwtDecoder decoder;

    @BeforeEach
    void freshSeed() {
        removeSeedUsers();
        seed.run(null);
    }

    // These rows really commit and the MySQL container is shared, so leave nothing behind.
    @AfterEach
    void removeSeedUsers() {
        for (DevSeedRunner.SeedUser user : DevSeedRunner.USERS) {
            jdbc.update("DELETE FROM user_roles WHERE user_id = ?", user.id().toString());
            jdbc.update("DELETE FROM users WHERE id = ?", user.id().toString());
        }
    }

    @Test
    void createsTheFourAgreedUsersWithTheirFixedIdsAndRoles() {
        assertThat(roleOf("10000000-0000-4000-8000-000000000001")).isEqualTo("ADMIN");
        assertThat(roleOf("20000000-0000-4000-8000-000000000001")).isEqualTo("TRAINER");
        assertThat(roleOf("20000000-0000-4000-8000-000000000002")).isEqualTo("TRAINER");
        assertThat(roleOf("30000000-0000-4000-8000-000000000001")).isEqualTo("LEARNER");
        assertThat(jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class,
                "20000000-0000-4000-8000-000000000001")).isEqualTo("trainer1@lms.local");
    }

    @Test
    void runningItAgainChangesNothing() {
        String hashBefore = hashOf("20000000-0000-4000-8000-000000000001");

        seed.run(null);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE created_by = 'dev-seed'", Integer.class))
                .isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_roles WHERE created_by = 'dev-seed'",
                Integer.class)).isEqualTo(4);
        assertThat(hashOf("20000000-0000-4000-8000-000000000001")).isEqualTo(hashBefore);
    }

    @Test
    void passwordIsStoredAsBcryptAndWorksForLogin() {
        String hash = hashOf("20000000-0000-4000-8000-000000000001");
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
        assertThat(passwords.matches(PASSWORD, hash)).isTrue();

        Jwt token = decoder.decode(auth.login(new LoginRequest("trainer1@lms.local", PASSWORD)).accessToken());

        assertThat(token.getSubject()).isEqualTo("20000000-0000-4000-8000-000000000001");
        assertThat(token.getClaimAsStringList("roles")).isEqualTo(List.of("TRAINER"));
    }

    @Test
    void refusesToStartWithoutAUsablePassword() {
        assertThatThrownBy(() -> new DevSeedRunner(jdbc, passwords, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DEV_SEED_PASSWORD");
        assertThatThrownBy(() -> new DevSeedRunner(jdbc, passwords, "short"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new DevSeedRunner(jdbc, passwords, "é".repeat(37)))
                .isInstanceOf(IllegalStateException.class);
    }

    private String roleOf(String userId) {
        return jdbc.queryForObject("SELECT r.name FROM user_roles ur JOIN roles r ON r.id = ur.role_id"
                + " WHERE ur.user_id = ?", String.class, userId);
    }

    private String hashOf(String userId) {
        return jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class, userId);
    }
}
