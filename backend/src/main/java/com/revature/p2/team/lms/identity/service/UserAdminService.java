package com.revature.p2.team.lms.identity.service;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.dto.AdminUserPage;
import com.revature.p2.team.lms.identity.dto.AdminUserResponse;
import com.revature.p2.team.lms.identity.model.Role;
import com.revature.p2.team.lms.identity.model.User;
import com.revature.p2.team.lms.identity.model.UserRole;
import com.revature.p2.team.lms.identity.repository.RoleRepository;
import com.revature.p2.team.lms.identity.repository.UserRepository;
import com.revature.p2.team.lms.identity.repository.UserRepository.UserRoleView;
import com.revature.p2.team.lms.identity.repository.UserRoleRepository;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin user management: list users, activate/deactivate, change roles.
 * The controller only lets ADMIN in. Changes reach a user's token at their next login.
 */
@Service
@Transactional
public class UserAdminService {

    static final int MAX_PAGE_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(UserAdminService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final CurrentUser currentUser;

    public UserAdminService(UserRepository userRepository, RoleRepository roleRepository,
                            UserRoleRepository userRoleRepository, CurrentUser currentUser) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.currentUser = currentUser;
    }

    /** A page of users sorted by id. Blank search lists everyone; size is kept between 1 and 100. */
    @Transactional(readOnly = true)
    public AdminUserPage listUsers(String search, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by("id"));
        String text = search == null ? "" : search.trim();
        Page<User> users = text.isEmpty() ? userRepository.findAll(pageable) : userRepository.search(text, pageable);

        Map<Long, Set<RoleName>> roles = activeRolesFor(users.getContent());
        List<AdminUserResponse> items = users.getContent().stream()
                .map(user -> AdminUserResponse.from(user, roles.getOrDefault(user.getId(), Set.of())))
                .toList();
        return new AdminUserPage(items, users.getNumber(), users.getSize(), users.getTotalElements(),
                users.getTotalPages());
    }

    @Transactional(readOnly = true)
    public AdminUserResponse getUser(Long userId) {
        return toResponse(findUser(userId));
    }

    /** Activates or deactivates (soft deletes) an account. An admin cannot deactivate themselves. */
    public AdminUserResponse updateStatus(Long userId, boolean active) {
        User user = findUser(userId);
        if (!active && user.getId().equals(currentUser.id())) {
            throw new ConflictException("CANNOT_DEACTIVATE_SELF", "You cannot deactivate your own account");
        }
        if (user.isActive() != active) {
            user.setActive(active);
            user.setModifiedBy(auditName());
            log.info("Admin id={} set user id={} active={}", currentUser.id(), user.getId(), active);
        }
        return toResponse(user);
    }

    /**
     * Replaces the user's roles with exactly this set. Existing role rows are switched on or off
     * (soft delete) instead of deleted, so history stays and the unique (user, role) rule holds.
     * An admin cannot remove their own ADMIN role.
     */
    public AdminUserResponse updateRoles(Long userId, Set<RoleName> roles) {
        User user = findUser(userId);
        if (user.getId().equals(currentUser.id()) && !roles.contains(RoleName.ADMIN)) {
            throw new ConflictException("CANNOT_REMOVE_OWN_ADMIN", "You cannot remove your own ADMIN role");
        }
        String by = auditName();
        Map<RoleName, UserRole> links = new EnumMap<>(RoleName.class);
        for (UserRole link : userRoleRepository.findByUser_Id(user.getId())) {
            links.put(link.getRole().getName(), link);
        }
        for (RoleName role : RoleName.values()) {
            boolean wanted = roles.contains(role);
            UserRole link = links.get(role);
            if (link == null && wanted) {
                UserRole created = new UserRole(user, findRole(role));
                created.setCreatedBy(by);
                created.setModifiedBy(by);
                userRoleRepository.save(created);
            } else if (link != null && link.isActive() != wanted) {
                link.setActive(wanted);
                link.setModifiedBy(by);
            }
        }
        userRoleRepository.flush();
        log.info("Admin id={} set roles of user id={} to {}", currentUser.id(), user.getId(), roles);
        return toResponse(user);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " was not found"));
    }

    private Role findRole(RoleName name) {
        return roleRepository.findByName(name)
                .orElseThrow(() -> new IllegalStateException(name + " role is missing; check the V2 migration"));
    }

    private AdminUserResponse toResponse(User user) {
        return AdminUserResponse.from(user, Set.copyOf(userRepository.findActiveRoleNames(user.getId())));
    }

    private Map<Long, Set<RoleName>> activeRolesFor(List<User> users) {
        Map<Long, Set<RoleName>> roles = new HashMap<>();
        if (users.isEmpty()) {
            return roles;
        }
        List<Long> ids = users.stream().map(User::getId).toList();
        for (UserRoleView row : userRepository.findActiveRolesForUsers(ids)) {
            roles.computeIfAbsent(row.getUserId(), id -> EnumSet.noneOf(RoleName.class)).add(row.getRoleName());
        }
        return roles;
    }

    private String auditName() {
        return currentUser.require().email();
    }
}
