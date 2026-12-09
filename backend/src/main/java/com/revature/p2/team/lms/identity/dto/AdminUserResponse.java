package com.revature.p2.team.lms.identity.dto;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.model.User;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

/** What an admin sees about a user on the Manage users page. Never contains the password hash. */
public record AdminUserResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        Set<RoleName> roles,
        boolean active,
        LocalDateTime createdAt) {

    public AdminUserResponse {
        // EnumSet keeps roles in a fixed order (ADMIN, TRAINER, LEARNER) so the JSON is stable.
        roles = roles == null || roles.isEmpty() ? Set.of() : EnumSet.copyOf(roles);
    }

    public static AdminUserResponse from(User user, Set<RoleName> roles) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                roles, user.isActive(), user.getCreatedAt());
    }
}
