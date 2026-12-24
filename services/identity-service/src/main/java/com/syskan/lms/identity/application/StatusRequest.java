package com.syskan.lms.identity.application;

import jakarta.validation.constraints.NotNull;

// Body of PATCH /api/v1/admin/users/{id}/status: {"active": false}
public record StatusRequest(@NotNull Boolean active) {
}
