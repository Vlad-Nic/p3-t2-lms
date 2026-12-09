package com.revature.p2.team.lms.identity.service;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.JwtService;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.dto.AuthResponse;
import com.revature.p2.team.lms.identity.dto.LoginRequest;
import com.revature.p2.team.lms.identity.dto.RegisterRequest;
import com.revature.p2.team.lms.identity.dto.UserResponse;
import com.revature.p2.team.lms.identity.model.Role;
import com.revature.p2.team.lms.identity.model.User;
import com.revature.p2.team.lms.identity.model.UserRole;
import com.revature.p2.team.lms.identity.repository.RoleRepository;
import com.revature.p2.team.lms.identity.repository.UserRepository;
import com.revature.p2.team.lms.identity.repository.UserRoleRepository;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration and login (P2-BE-003). */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    // Checked against when the email is unknown, so "no such user" takes as long as "wrong password".
    private final String dummyHash;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       UserRoleRepository userRoleRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password");
    }

    /** Creates an active LEARNER account. 409 EMAIL_ALREADY_REGISTERED if the email is taken. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalise(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "An account with this email already exists");
        }
        Role learner = roleRepository.findByName(RoleName.LEARNER)
                .orElseThrow(() -> new IllegalStateException("LEARNER role is missing; check the V2 migration"));

        User user = userRepository.save(new User(email, passwordEncoder.encode(request.password()),
                request.firstName().trim(), request.lastName().trim()));
        userRoleRepository.save(new UserRole(user, learner));
        log.info("Registered user id={}", user.getId());

        return new UserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                EnumSet.of(RoleName.LEARNER));
    }

    /**
     * Checks the password and issues a JWT.
     * 401 for unknown email or wrong password (same message, so emails can't be probed);
     * 403 ACCOUNT_INACTIVE only after the right password for a soft-deleted account.
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalise(request.email())).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "This account has been deactivated");
        }

        Set<RoleName> roles = EnumSet.noneOf(RoleName.class);
        roles.addAll(userRepository.findActiveRoleNames(user.getId()));
        String token = jwtService.issue(new AuthenticatedUser(user.getId(), user.getEmail(), roles));
        log.info("User id={} logged in", user.getId());

        UserResponse body = new UserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(), roles);
        return AuthResponse.bearer(token, jwtService.expiresInSeconds(), body);
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
