package com.revature.p2.team.lms.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "test-secret-that-is-definitely-longer-than-32-bytes";
    private static final JwtProperties PROPS = new JwtProperties(SECRET, Duration.ofMinutes(30));

    private final JwtService service = new JwtService(PROPS);

    @Test
    void issuedTokenParsesBackToSameUser() {
        AuthenticatedUser user = new AuthenticatedUser(7L, "learner1@lms.dev", Set.of(RoleName.LEARNER, RoleName.TRAINER));

        AuthenticatedUser parsed = service.parse(service.issue(user));

        assertThat(parsed).isEqualTo(user);
        assertThat(service.expiresInSeconds()).isEqualTo(1800);
    }

    @Test
    void userWithNoRolesRoundTripsToEmptySet() {
        AuthenticatedUser parsed = service.parse(service.issue(new AuthenticatedUser(1L, "a@b.co", null)));

        assertThat(parsed.roles()).isEmpty();
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = service.issue(new AuthenticatedUser(1L, "a@b.co", Set.of(RoleName.LEARNER)));
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertThatThrownBy(() -> service.parse(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtService other = new JwtService(new JwtProperties("another-secret-that-is-also-longer-than-32-bytes", null));
        String foreign = other.issue(new AuthenticatedUser(1L, "a@b.co", Set.of(RoleName.ADMIN)));

        assertThatThrownBy(() -> service.parse(foreign)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        String old = new JwtService(PROPS, twoHoursAgo).issue(new AuthenticatedUser(1L, "a@b.co", Set.of()));

        assertThatThrownBy(() -> service.parse(old)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void garbageIsRejected() {
        assertThatThrownBy(() -> service.parse("not-a-jwt")).isInstanceOf(JwtException.class);
    }

    @Test
    void weakSecretStopsStartup() {
        assertThatThrownBy(() -> new JwtProperties("short", null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties(null, null)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void missingOrInvalidExpiryDefaultsToOneHour() {
        assertThat(new JwtProperties(SECRET, null).expiry()).isEqualTo(Duration.ofHours(1));
        assertThat(new JwtProperties(SECRET, Duration.ZERO).expiry()).isEqualTo(Duration.ofHours(1));
        assertThat(new JwtProperties(SECRET, Duration.ofMinutes(-5)).expiry()).isEqualTo(Duration.ofHours(1));
    }
}
