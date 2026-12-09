package com.revature.p2.team.lms.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings from application.yml (lms.security.jwt.*).
 * The secret comes from the JWT_SECRET environment variable and is never committed.
 * HS256 needs at least 32 bytes, so the app refuses to start with a weaker secret.
 */
@ConfigurationProperties(prefix = "lms.security.jwt")
public record JwtProperties(String secret, Duration expiry) {

    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "lms.security.jwt.secret (env JWT_SECRET) must be at least " + MIN_SECRET_BYTES + " characters");
        }
        if (expiry == null || expiry.isZero() || expiry.isNegative()) {
            expiry = Duration.ofHours(1);
        }
    }
}
