package com.syskan.lms.course.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtRolesConverterTest {
    private final JwtRolesConverter converter = new JwtRolesConverter();

    @Test
    void mapsIdentityRolesToSpringAuthorities() {
        Jwt jwt = token(List.of("ADMIN", "TRAINER", "LEARNER"));

        assertThat(converter.convert(jwt))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN", "ROLE_TRAINER", "ROLE_LEARNER");
    }

    @Test
    void ignoresRolesOutsideTheIdentityContract() {
        Jwt jwt = token(List.of("TRAINER", "SUPERUSER"));

        assertThat(converter.convert(jwt))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_TRAINER");
    }

    @Test
    void returnsNoAuthoritiesWhenRolesClaimIsMissing() {
        // Spring's Jwt builder requires at least one claim; sub is present while roles is absent.
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "RS256").claim("sub", "test-user").build();

        assertThat(converter.convert(jwt)).isEmpty();
    }

    private Jwt token(List<String> roles) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("roles", roles)
                .build();
    }
}
