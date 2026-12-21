package com.syskan.lms.notification.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtPolicyTest {

    private final JwtPolicy policy = new JwtPolicy("lms-api");

    @Test
    void acceptsAValidToken() {
        assertThat(policy.validate(token(b -> { })).hasErrors()).isFalse();
    }

    @Test
    void rejectsWrongAudience() {
        assertRejected(b -> b.audience(List.of("other-api")), "audience");
        assertRejected(b -> b.audience(List.of("lms-api", "other-api")), "audience");
    }

    @Test
    void rejectsMissingOrPastExpiry() {
        assertRejected(b -> b.claims(c -> c.remove("exp")), "exp");
        assertRejected(b -> b.issuedAt(Instant.now().minusSeconds(120)).expiresAt(Instant.now().minusSeconds(60)), "exp");
    }

    @Test
    void rejectsInactiveUsers() {
        assertRejected(b -> b.claim("status", "LOCKED"), "status");
        assertRejected(b -> b.claims(c -> c.remove("status")), "status");
    }

    @Test
    void rejectsBadRoles() {
        assertRejected(b -> b.claim("roles", List.of()), "roles");
        assertRejected(b -> b.claim("roles", "LEARNER"), "roles");
        assertRejected(b -> b.claim("roles", List.of("LEARNER", "ROOT")), "roles");
    }

    @Test
    void rejectsNonUuidSubjects() {
        assertRejected(b -> b.subject("learner1"), "sub");
        assertRejected(b -> b.subject(UUID.randomUUID().toString().replace("-", "")), "sub");
        assertRejected(b -> b.claims(c -> c.remove("sub")), "sub");
    }

    @Test
    void factoryAlsoChecksTheIssuer() {
        OAuth2TokenValidator<Jwt> validator = JwtPolicy.forIssuerAndAudience("lms-identity-service", "lms-api");

        assertThat(validator.validate(token(b -> { })).hasErrors()).isFalse();
        assertThat(validator.validate(token(b -> b.issuer("someone-else"))).hasErrors()).isTrue();
    }

    private void assertRejected(Consumer<Jwt.Builder> change, String claim) {
        var result = policy.validate(token(change));
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).anyMatch(e -> e.getDescription().equals("Invalid " + claim + " claim"));
    }

    private static Jwt token(Consumer<Jwt.Builder> change) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer("lms-identity-service")
                .audience(List.of("lms-api"))
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .claim("status", "ACTIVE")
                .claim("roles", List.of("LEARNER"));
        change.accept(builder);
        return builder.build();
    }
}
