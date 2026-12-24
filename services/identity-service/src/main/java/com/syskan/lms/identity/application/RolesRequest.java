package com.syskan.lms.identity.application;

import com.syskan.lms.identity.domain.RoleName;
import jakarta.validation.constraints.NotNull;
import java.util.List;

// Body of PUT /api/v1/admin/users/{id}/roles: {"roles": ["TRAINER", "LEARNER"]}.
// An empty list reaches the domain rule and gets 400 ROLES_REQUIRED; an unknown name is 400 MALFORMED_REQUEST.
public record RolesRequest(@NotNull List<RoleName> roles) {
}
