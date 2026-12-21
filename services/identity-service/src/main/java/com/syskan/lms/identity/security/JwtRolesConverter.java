package com.syskan.lms.identity.security;

import java.util.Collection;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Turns the "roles" claim (["ADMIN","TRAINER"]) into ROLE_ADMIN, ROLE_TRAINER, so
// @PreAuthorize("hasRole('ADMIN')") works. Self-contained on purpose: every other service can
// copy this one class as-is when it switches from X-User headers to JWT (ADR 0002).
public class JwtRolesConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String ROLES_CLAIM = "roles";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(ROLES_CLAIM);
        Collection<GrantedAuthority> authorities = roles == null
                ? List.of()
                : roles.stream().<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
        // The principal name is the user UUID (sub).
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
