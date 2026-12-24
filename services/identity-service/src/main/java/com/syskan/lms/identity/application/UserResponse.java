package com.syskan.lms.identity.application;

import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.domain.UserStatus;
import java.util.List;
import java.util.UUID;

// What the API shows about a user. Never the password hash or the lockout fields.
// active is the same as status == ACTIVE; the P2 admin page reads it.
// from() reads the LAZY roles, so it must run inside the service's transaction.
public record UserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        UserStatus status,
        boolean active,
        List<RoleName> roles) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getPhone(), user.getStatus(), user.isActive(), user.roleNames().stream().sorted().toList());
    }
}
