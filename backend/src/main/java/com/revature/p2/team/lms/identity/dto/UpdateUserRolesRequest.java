package com.revature.p2.team.lms.identity.dto;

import com.revature.p2.team.lms.common.security.RoleName;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/**
 * Body of PUT /api/v1/admin/users/{id}/roles: the user's complete new set of roles,
 * for example {"roles": ["TRAINER", "LEARNER"]}. Roles not in the list are removed.
 */
public record UpdateUserRolesRequest(@NotEmpty Set<@NotNull RoleName> roles) {
}
