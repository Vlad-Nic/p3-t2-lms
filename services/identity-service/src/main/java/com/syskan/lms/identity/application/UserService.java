package com.syskan.lms.identity.application;

import com.syskan.lms.identity.domain.IdentityException;
import com.syskan.lms.identity.infrastructure.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Reading users. Admin search and changes come in PR 3.
@Service
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    // GET /users/me (FR-003): the caller's own profile, by the sub of their token.
    @Transactional(readOnly = true)
    public UserResponse me(UUID userId) {
        return users.findWithRolesById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new IdentityException(IdentityException.USER_NOT_FOUND,
                        "User " + userId + " was not found"));
    }
}
