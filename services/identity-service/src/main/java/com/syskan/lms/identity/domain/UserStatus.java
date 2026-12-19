package com.syskan.lms.identity.domain;

// ACTIVE users can log in; INACTIVE users cannot (FR-005). Replaces P2's is_active flag
// and becomes the JWT "status" claim and the UserStatusChanged event payload later.
public enum UserStatus {
    ACTIVE,
    INACTIVE
}
