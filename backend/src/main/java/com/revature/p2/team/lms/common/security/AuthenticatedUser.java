package com.revature.p2.team.lms.common.security;

import java.util.Set;

/**
 * Who is calling: user id, email and roles, taken from the JWT.
 * Safe to pass between modules (no password, no token).
 */
public record AuthenticatedUser(Long id, String email, Set<RoleName> roles) {

    public AuthenticatedUser {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    public boolean hasRole(RoleName role) {
        return roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole(RoleName.ADMIN);
    }
}
