package com.revature.p2.team.lms.identity.dto;

import jakarta.validation.constraints.NotNull;

/** Body of PATCH /api/v1/admin/users/{id}/status: {"active": false} deactivates the account. */
public record UpdateUserStatusRequest(@NotNull Boolean active) {
}
