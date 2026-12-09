package com.revature.p2.team.lms.identity.dto;

import com.revature.p2.team.lms.common.security.RoleName;
import java.util.Set;

/**
 * What other modules may know about a user. No password hash, no audit fields.
 * active = false means the account is deactivated (soft deleted).
 */
public record UserSummary(
        Long id,
        String email,
        String firstName,
        String lastName,
        Set<RoleName> roles,
        boolean active) {

    public UserSummary {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    public boolean hasRole(RoleName role) {
        return roles.contains(role);
    }
}
