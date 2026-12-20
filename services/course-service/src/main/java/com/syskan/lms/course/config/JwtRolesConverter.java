package com.syskan.lms.course.config;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

// Convert the identity service's uppercase roles claim to Spring Security authorities.
@Component
public class JwtRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {
    static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "TRAINER", "LEARNER");

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Object claim = jwt.getClaims().get("roles");
        if (!(claim instanceof Collection<?> roleClaims)) {
            return List.of();
        }

        // Only roles in ADR 0002 can grant access; unknown claim values grant nothing.
        return roleClaims.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(ALLOWED_ROLES::contains)
                .distinct()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
