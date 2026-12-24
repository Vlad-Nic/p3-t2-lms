package com.syskan.lms.identity.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.identity.application.TokenResponse;
import com.syskan.lms.identity.domain.Role;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

// TDD: the token contract (ADR 0002) as tests. Signs with our key, checks with the same decoder
// the security filter uses, so a contract change breaks the build.
class TokenServiceTest {

    private static final JwtProperties PROPERTIES =
            new JwtProperties("lms-identity-service", "lms-api", Duration.ofMinutes(15), null);

    private final RsaKeys keys = RsaKeyLoader.generate();
    private final SecurityConfig config = new SecurityConfig();
    private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final JwtDecoder decoder = config.jwtDecoder(keys, PROPERTIES);

    @Test
    void accessTokenFollowsTheContract() {
        User user = learner();
        user.replaceRoles(List.of(new Role(RoleName.TRAINER, null), new Role(RoleName.LEARNER, null)), null);

        TokenResponse response = service(PROPERTIES).issue(user);
        Jwt jwt = decoder.decode(response.accessToken());

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900);
        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256").containsEntry("kid", keys.keyId());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("lms-identity-service");
        assertThat(jwt.getAudience()).containsExactly("lms-api");
        assertThat(jwt.getSubject()).isEqualTo(user.getId().toString());
        assertThat(jwt.getClaimAsString("email")).isEqualTo("ana@example.com");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("LEARNER", "TRAINER");
        assertThat(jwt.getClaimAsString("status")).isEqualTo("ACTIVE");
        assertThat(UUID.fromString(jwt.getId())).isNotNull();
        assertThat(jwt.getIssuedAt()).isEqualTo(now);
        assertThat(jwt.getExpiresAt()).isEqualTo(now.plusSeconds(900));
        assertThat(response.user().email()).isEqualTo("ana@example.com");
        assertThat(response.user().firstName()).isEqualTo("Ana");
        assertThat(response.user().roles()).containsExactlyInAnyOrder(RoleName.LEARNER, RoleName.TRAINER);
    }

    @Test
    void eachTokenGetsItsOwnId() {
        User user = learner();

        String first = decoder.decode(service(PROPERTIES).issue(user).accessToken()).getId();
        String second = decoder.decode(service(PROPERTIES).issue(user).accessToken()).getId();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() {
        JwtProperties other = new JwtProperties("someone-else", "lms-api", Duration.ofMinutes(15), null);
        String token = service(other).issue(learner()).accessToken();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenForAnotherAudienceIsRejected() {
        JwtProperties other = new JwtProperties("lms-identity-service", "another-api", Duration.ofMinutes(15), null);
        String token = service(other).issue(learner()).accessToken();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        RsaKeys otherKeys = RsaKeyLoader.generate();
        String token = new TokenService(config.jwtEncoder(otherKeys), PROPERTIES, otherKeys, clock)
                .issue(learner()).accessToken();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock longAgo = Clock.fixed(now.minus(Duration.ofHours(1)), ZoneOffset.UTC);
        String token = new TokenService(config.jwtEncoder(keys), PROPERTIES, keys, longAgo)
                .issue(learner()).accessToken();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    private TokenService service(JwtProperties properties) {
        return new TokenService(config.jwtEncoder(keys), properties, keys, clock);
    }

    private static User learner() {
        return User.registerLearner("ana@example.com", "hash", "Ana", "Lima", new Role(RoleName.LEARNER, null));
    }
}
