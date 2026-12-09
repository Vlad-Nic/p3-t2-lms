package com.revature.p2.team.lms.identity.service;

import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import com.revature.p2.team.lms.identity.model.User;
import com.revature.p2.team.lms.identity.repository.UserRepository;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class IdentityServiceImpl implements IdentityService {

    private final UserRepository userRepository;

    public IdentityServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public long countActiveUsers() {
        return userRepository.countByActiveTrue();
    }

    @Override
    public Optional<UserSummary> findUserById(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return userRepository.findById(userId).map(this::toSummary);
    }

    @Override
    public boolean isActiveUserWithRole(Long userId, RoleName role) {
        return findUserById(userId)
                .map(user -> user.active() && user.hasRole(role))
                .orElse(false);
    }

    private UserSummary toSummary(User user) {
        List<RoleName> roleNames = userRepository.findActiveRoleNames(user.getId());
        Set<RoleName> roles = roleNames.isEmpty() ? Set.of() : EnumSet.copyOf(roleNames);
        return new UserSummary(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                roles,
                user.isActive());
    }
}
