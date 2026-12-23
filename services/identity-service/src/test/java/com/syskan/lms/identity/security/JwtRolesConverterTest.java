package com.syskan.lms.identity.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtRolesConverterTest {

    private final JwtRolesConverter converter = new JwtRolesConverter();

    @Test
    void rolesClaimBecomesRoleAuthoritiesAndSubIsTheName() {
        Jwt jwt = jwt().claim("roles", List.of("ADMIN", "TRAINER")).build();

        AbstractAuthenticationToken auth = converter.convert(jwt);

        assertThat(auth.getName()).isEqualTo("user-uuid");
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN", "ROLE_TRAINER");
    }

    @Test
    void tokenWithoutRolesHasNoAuthorities() {
        Jwt jwt = jwt().claim("email", "ana@example.com").build();

        assertThat(converter.convert(jwt).getAuthorities()).isEmpty();
    }

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("user-uuid");
    }
}
