package com.syskan.lms.content.security;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

public class JwtPolicy implements OAuth2TokenValidator<Jwt> {

    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "TRAINER", "LEARNER");

    public static OAuth2TokenValidator<Jwt> forIssuer(String issuer) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new JwtPolicy()
        );
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {

        List<String> audiences = jwt.getAudience();

        if (!List.of("lms-api").equals(audiences)) {
            return invalid();
        }

        if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) {
            return invalid();
        }

        if (!"ACTIVE".equals(jwt.getClaims().get("status"))) {
            return invalid();
        }

        Object roles = jwt.getClaims().get("roles");

        if (!(roles instanceof Collection<?> values) || values.isEmpty()) {
            return invalid();
        }

        if (!values.stream().allMatch(String.class::isInstance)) {
            return invalid();
        }

        if (!values.stream().allMatch(ALLOWED_ROLES::contains)) {
            return invalid();
        }

        try {
            String subject = jwt.getSubject();

            if (subject == null || !UUID.fromString(subject).toString().equalsIgnoreCase(subject)) {
                return invalid();
            }
        } catch (IllegalArgumentException ex) {
            return invalid();
        }

        return OAuth2TokenValidatorResult.success();
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "Required token claims are invalid", null)
        );
    }
}