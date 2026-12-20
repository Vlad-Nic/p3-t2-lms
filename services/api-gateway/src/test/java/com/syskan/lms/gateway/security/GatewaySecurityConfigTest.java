package com.syskan.lms.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class GatewaySecurityConfigTest {

    private final OAuth2TokenValidator<Jwt> validator = GatewaySecurityConfig.validator(
            new GatewayProperties.JwtSettings("lms-identity-service", "lms-api", "http://unused"));

    @Test
    void rolesBecomeRoleAuthoritiesAndSubIsTheName() {
        Jwt jwt = jwt().claim("roles", List.of("ADMIN")).build();

        var auth = GatewaySecurityConfig.toAuthentication(jwt);

        assertThat(auth.getName()).isEqualTo("user-uuid");
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void tokenWithoutRolesHasNoAuthorities() {
        assertThat(GatewaySecurityConfig.toAuthentication(jwt().build()).getAuthorities()).isEmpty();
    }

    @Test
    void validatorNeedsOurIssuerAndAudience() {
        Jwt good = jwt().issuer("lms-identity-service").audience(List.of("lms-api")).build();
        Jwt noAudience = jwt().issuer("lms-identity-service").build();
        Jwt otherAudience = jwt().issuer("lms-identity-service").audience(List.of("other")).build();

        assertThat(validator.validate(good).hasErrors()).isFalse();
        assertThat(validator.validate(noAudience).hasErrors()).isTrue();
        assertThat(validator.validate(otherAudience).hasErrors()).isTrue();
    }

    private static Jwt.Builder jwt() {
        Instant now = Instant.now();
        return Jwt.withTokenValue("t").header("alg", "RS256").subject("user-uuid")
                .issuedAt(now).expiresAt(now.plusSeconds(900));
    }
}
