package com.syskan.lms.identity.application;

import com.syskan.lms.identity.domain.IdentityException;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.domain.UserStatus;
import com.syskan.lms.identity.infrastructure.RoleRepository;
import com.syskan.lms.identity.infrastructure.UserRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Admin user management (FR-004, FR-005). The controller lets only ADMIN in; the rules
// (no self-deactivation, no removing your own ADMIN, at least one role) live in User.
// A change shows up in the user's next token: one already issued keeps its roles until it
// expires (15 minutes, ADR 0002).
@Service
@Transactional
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserRepository users;
    private final RoleRepository roles;

    public AdminUserService(UserRepository users, RoleRepository roles) {
        this.users = users;
        this.roles = roles;
    }

    // Text is matched anywhere in email, first or last name; blank text lists everyone.
    @Transactional(readOnly = true)
    public AdminUserPage list(String search, int page, int size) {
        PageRequest request = PageRequest.of(page, size, Sort.by("email").and(Sort.by("id")));
        return AdminUserPage.from(users.search(search.strip(), request).map(UserResponse::from));
    }

    public UserResponse changeStatus(UUID userId, boolean active, UUID adminId) {
        User user = find(userId);
        user.changeStatus(active ? UserStatus.ACTIVE : UserStatus.INACTIVE, adminId);
        log.info("Admin id={} set user id={} active={}", adminId, userId, active);
        return UserResponse.from(user);
    }

    public UserResponse changeRoles(UUID userId, List<RoleName> wanted, UUID adminId) {
        User user = find(userId);
        user.replaceRoles(roles.findByNameIn(wanted), adminId);
        log.info("Admin id={} set user id={} roles={}", adminId, userId, wanted);
        return UserResponse.from(user);
    }

    private User find(UUID userId) {
        return users.findWithRolesById(userId)
                .orElseThrow(() -> new IdentityException(IdentityException.USER_NOT_FOUND,
                        "User " + userId + " was not found"));
    }
}
