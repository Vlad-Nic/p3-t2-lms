package com.syskan.lms.notification.security;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

public class JwtPolicy implements OAuth2TokenValidator<Jwt> {

    static final Set<String> ROLES = Set.of("ADMIN", "TRAINER", "LEARNER");

    private final String audience;

    JwtPolicy(String audience) {
        this.audience = audience;
    }

    public static OAuth2TokenValidator<Jwt> forIssuerAndAudience(String issuer, String audience) {
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
                new JwtPolicy(audience));
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (!List.of(audience).equals(jwt.getAudience())) {
            return invalid("audience");
        }
        if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) {
            return invalid("exp");
        }
        if (!"ACTIVE".equals(jwt.getClaims().get("status"))) {
            return invalid("status");
        }
        if (!(jwt.getClaims().get("roles") instanceof Collection<?> roles) || roles.isEmpty()
                || !roles.stream().allMatch(ROLES::contains)) {
            return invalid("roles");
        }
        if (!isUuid(jwt.getSubject())) {
            return invalid("sub");
        }
        return OAuth2TokenValidatorResult.success();
    }

    private static boolean isUuid(String subject) {
        try {
            return subject != null && UUID.fromString(subject).toString().equalsIgnoreCase(subject);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static OAuth2TokenValidatorResult invalid(String claim) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid " + claim + " claim", null));
    }
}
