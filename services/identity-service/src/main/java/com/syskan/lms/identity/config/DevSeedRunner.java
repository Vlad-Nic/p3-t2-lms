package com.syskan.lms.identity.config;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// DEV ONLY (Docker Compose): creates 4 demo users with FIXED ids, so other services can put
// these ids in their own seed data (e.g. course-service trainers). Off unless DEV_SEED_ENABLED=true.
// The password comes from infra/.env (DEV_SEED_PASSWORD), never from the repo.
// Safe to run at every start: users that already exist are left alone.
@Component
@ConditionalOnProperty(prefix = "identity.dev-seed", name = "enabled", havingValue = "true")
public class DevSeedRunner implements ApplicationRunner {

    public record SeedUser(UUID id, String email, String firstName, String lastName, UUID roleId) {
    }

    // Role ids are the fixed ones from V1__baseline.sql.
    static final UUID ADMIN_ROLE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static final UUID TRAINER_ROLE = UUID.fromString("00000000-0000-0000-0000-000000000002");
    static final UUID LEARNER_ROLE = UUID.fromString("00000000-0000-0000-0000-000000000003");

    // Agreed with the team (course-service uses the trainer ids). Do not change them.
    public static final List<SeedUser> USERS = List.of(
            new SeedUser(UUID.fromString("10000000-0000-4000-8000-000000000001"), "admin@lms.local",
                    "Demo", "Admin", ADMIN_ROLE),
            new SeedUser(UUID.fromString("20000000-0000-4000-8000-000000000001"), "trainer1@lms.local",
                    "Demo", "Trainer One", TRAINER_ROLE),
            new SeedUser(UUID.fromString("20000000-0000-4000-8000-000000000002"), "trainer2@lms.local",
                    "Demo", "Trainer Two", TRAINER_ROLE),
            new SeedUser(UUID.fromString("30000000-0000-4000-8000-000000000001"), "learner1@lms.local",
                    "Demo", "Learner One", LEARNER_ROLE));

    private static final Logger log = LoggerFactory.getLogger(DevSeedRunner.class);
    private static final int MIN_LENGTH = 8;
    private static final int BCRYPT_MAX_BYTES = 72;

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final String password;

    public DevSeedRunner(JdbcTemplate jdbc, PasswordEncoder passwords,
                         @Value("${identity.dev-seed.password:}") String password) {
        if (password == null || password.length() < MIN_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            // Fail at start-up: a dev seed without a usable password is a setup mistake.
            throw new IllegalStateException(
                    "DEV_SEED_ENABLED is true but DEV_SEED_PASSWORD is missing or not 8 to 72 bytes");
        }
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int created = 0;
        for (SeedUser user : USERS) {
            Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id = ?", Integer.class,
                    user.id().toString());
            if (!Integer.valueOf(0).equals(existing)) {
                continue;
            }
            jdbc.update("INSERT INTO users (id, email, password_hash, first_name, last_name, created_by)"
                            + " VALUES (?, ?, ?, ?, ?, 'dev-seed')",
                    user.id().toString(), user.email(), passwords.encode(password), user.firstName(),
                    user.lastName());
            jdbc.update("INSERT INTO user_roles (id, user_id, role_id, created_by) VALUES (?, ?, ?, 'dev-seed')",
                    UUID.randomUUID().toString(), user.id().toString(), user.roleId().toString());
            created++;
        }
        log.warn("Dev seed: {} demo user(s) created, {} already there. Never enable this outside local dev.",
                created, USERS.size() - created);
    }
}
