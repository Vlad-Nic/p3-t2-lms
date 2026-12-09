package com.revature.p2.team.lms.identity.service;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import java.util.Optional;

/**
 * The identity module's public contract for other modules (M2-M6).
 * Use this instead of reaching into identity tables or repositories.
 * In unit tests, mock it: {@code @Mock IdentityService identityService;}
 */
public interface IdentityService {

    /** Count active user accounts. */
    long countActiveUsers();

    /** The user with this id (active or not), or empty if no such user exists. */
    Optional<UserSummary> findUserById(Long userId);

    /** True only if the user exists, is active, and currently has the role. */
    boolean isActiveUserWithRole(Long userId, RoleName role);
}
