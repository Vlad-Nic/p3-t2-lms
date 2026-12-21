package com.syskan.lms.course.config;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

// Enforce the identity contract after the decoder has verified the JWT signature.
public class IdentityJwtValidator implements OAuth2TokenValidator<Jwt> {
    private final OAuth2TokenValidator<Jwt> issuerAndTimestampValidator;
    private final String requiredAudience;

    public IdentityJwtValidator(String issuer, String requiredAudience) {
        this.issuerAndTimestampValidator = JwtValidators.createDefaultWithIssuer(issuer);
        this.requiredAudience = requiredAudience;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        OAuth2TokenValidatorResult standardResult = issuerAndTimestampValidator.validate(jwt);
        if (standardResult.hasErrors()) {
            return standardResult;
        }

        // The contract requires exp even though the standard timestamp validator allows it to be absent.
        if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) {
            return invalid();
        }
        // ADR 0002 says aud must contain lms-api; other audiences may also be present.
        if (jwt.getAudience() == null || !jwt.getAudience().contains(requiredAudience)) {
            return invalid();
        }
        if (!"ACTIVE".equals(jwt.getClaimAsString("status"))) {
            return invalid();
        }
        if (!hasValidRoles(jwt.getClaims().get("roles")) || !hasCanonicalUuidSubject(jwt.getSubject())) {
            return invalid();
        }

        return OAuth2TokenValidatorResult.success();
    }

    private boolean hasValidRoles(Object claim) {
        return claim instanceof Collection<?> roles
                && !roles.isEmpty()
                && roles.stream().allMatch(String.class::isInstance)
                && roles.stream().map(String.class::cast).allMatch(JwtRolesConverter.ALLOWED_ROLES::contains);
    }

    private boolean hasCanonicalUuidSubject(String subject) {
        if (subject == null) {
            return false;
        }
        try {
            return UUID.fromString(subject).toString().equalsIgnoreCase(subject);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "Required token claims are invalid", null));
    }
}
