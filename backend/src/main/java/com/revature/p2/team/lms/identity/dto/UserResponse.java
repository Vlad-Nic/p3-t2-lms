package com.revature.p2.team.lms.identity.dto;

import com.revature.p2.team.lms.common.security.RoleName;
import java.util.Set;

/** Public view of a user. Never contains the password hash. */
public record UserResponse(Long id, String email, String firstName, String lastName, Set<RoleName> roles) {

    public static UserResponse from(UserSummary summary) {
        return new UserResponse(summary.id(), summary.email(), summary.firstName(), summary.lastName(), summary.roles());
    }
}
