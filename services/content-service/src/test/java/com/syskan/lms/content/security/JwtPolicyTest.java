package com.syskan.lms.content.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtPolicyTest {

    private final JwtPolicy policy = new JwtPolicy();

    private Jwt.Builder validJwtBuilder() {
        return Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(UUID.randomUUID().toString())
                .audience(List.of("lms-api"))
                .claim("status", "ACTIVE")
                .claim("roles", List.of("LEARNER"))
                .expiresAt(Instant.now().plusSeconds(3600));
    }

    @Test
    void validate_shouldSucceedForValidToken() {
        Jwt jwt = validJwtBuilder().build();

        OAuth2TokenValidatorResult result = policy.validate(jwt);

        assertFalse(result.hasErrors());
    }

    @Test
    void validate_shouldSucceedForAllAllowedRoles() {
        Jwt jwt = validJwtBuilder()
                .claim("roles", List.of("ADMIN", "TRAINER", "LEARNER"))
                .build();

        assertFalse(policy.validate(jwt).hasErrors());
    }

    // ---- audience ----

    @Test
    void validate_shouldFailWhenAudienceMissing() {
        Jwt jwt = validJwtBuilder().audience(Collections.emptyList()).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenAudienceWrong() {
        Jwt jwt = validJwtBuilder().audience(List.of("other-api")).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    // ---- expiry ----

    @Test
    void validate_shouldFailWhenExpiresAtNull() {
        Jwt jwt = validJwtBuilder().expiresAt((Instant) null).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenExpired() {
        Jwt jwt = validJwtBuilder().expiresAt(Instant.now().minusSeconds(60)).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    // ---- status ----

    @Test
    void validate_shouldFailWhenStatusNotActive() {
        Jwt jwt = validJwtBuilder().claim("status", "SUSPENDED").build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenStatusNull() {
        Jwt jwt = validJwtBuilder().claim("status", null).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    // ---- roles ----

    @Test
    void validate_shouldFailWhenRolesMissing() {
        Jwt jwt = validJwtBuilder().claim("roles", null).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenRolesNotCollection() {
        Jwt jwt = validJwtBuilder().claim("roles", "LEARNER").build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenRolesEmpty() {
        Jwt jwt = validJwtBuilder().claim("roles", Collections.emptyList()).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenRolesContainNonString() {
        Jwt jwt = validJwtBuilder().claim("roles", Arrays.asList("LEARNER", 42)).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenRolesContainUnknownRole() {
        Jwt jwt = validJwtBuilder().claim("roles", List.of("LEARNER", "SUPERUSER")).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    // ---- subject ----

    @Test
    void validate_shouldFailWhenSubjectNull() {
        Jwt jwt = validJwtBuilder().subject(null).build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldFailWhenSubjectNotUuid() {
        Jwt jwt = validJwtBuilder().subject("not-a-uuid").build();

        assertTrue(policy.validate(jwt).hasErrors());
    }

    @Test
    void validate_shouldSucceedWhenSubjectIsLowercaseUuid() {
        String lower = UUID.randomUUID().toString();
        Jwt jwt = validJwtBuilder().subject(lower).build();

        assertFalse(policy.validate(jwt).hasErrors());
    }

    // ---- forIssuer ----

    @Test
    void forIssuer_shouldReturnDelegatingValidator() {
        OAuth2TokenValidator<Jwt> validator = JwtPolicy.forIssuer("https://issuer.example");

        assertNotNull(validator);
        // A valid token without an issuer should fail because the default issuer validator requires it
        Jwt jwt = validJwtBuilder().build();
        assertTrue(validator.validate(jwt).hasErrors());
    }

    @Test
    void forIssuer_shouldAcceptValidTokenWithMatchingIssuer() {
        String issuer = "https://issuer.example";
        OAuth2TokenValidator<Jwt> validator = JwtPolicy.forIssuer(issuer);

        Jwt jwt = validJwtBuilder()
                .issuer(issuer)
                .build();

        assertFalse(validator.validate(jwt).hasErrors());
    }
}