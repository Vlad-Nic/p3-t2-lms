package com.syskan.lms.identity.application;

import com.syskan.lms.identity.domain.IdentityException;
import com.syskan.lms.identity.domain.Role;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.infrastructure.RoleRepository;
import com.syskan.lms.identity.infrastructure.UserRepository;
import com.syskan.lms.identity.security.TokenService;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Register (FR-001) and login (FR-002). Rules:
//   * self-registration always gives LEARNER;
//   * a wrong email and a wrong password get the SAME answer (INVALID_CREDENTIALS), and an unknown
//     email still runs one bcrypt check, so neither the answer nor its timing reveals who has an account;
//   * 5 wrong passwords in a row lock the account for 15 minutes (User.recordFailedLogin);
//   * a locked or INACTIVE account gets no token.
// Logs carry user ids only: never emails, passwords, hashes or tokens (NFR-009).
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    private final Clock clock;
    // A real bcrypt hash of a random value, checked when the email is unknown (timing, see above).
    private final String dummyHash;

    public AuthService(UserRepository users, RoleRepository roles, PasswordEncoder passwords,
                       TokenService tokens, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
        this.tokens = tokens;
        this.clock = clock;
        this.dummyHash = passwords.encode("no-such-user-" + System.nanoTime());
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = User.normaliseEmail(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        Role learner = roles.findByName(RoleName.LEARNER)
                .orElseThrow(() -> new IllegalStateException("The LEARNER role is missing; was V1 applied?"));
        User user = User.registerLearner(email, passwords.encode(request.password()),
                request.firstName(), request.lastName(), learner);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two registrations with the same email at the same moment: the unique key decides.
            // Any other database error is NOT a duplicate email, so it goes on as a 500.
            if (isDuplicateEmail(e)) {
                throw emailTaken();
            }
            throw e;
        }
        log.info("Registered user id={}", user.getId());
        return UserResponse.from(user);
    }

    // noRollbackFor: a wrong password throws, but the failed-login count must still be saved,
    // otherwise the lockout could never trigger.
    @Transactional(noRollbackFor = IdentityException.class)
    public TokenResponse login(LoginRequest request) {
        Optional<User> found = users.findByEmail(User.normaliseEmail(request.email()));
        if (found.isEmpty()) {
            passwords.matches(request.password(), dummyHash);
            throw invalidCredentials();
        }
        User user = found.get();
        Instant now = clock.instant();
        if (user.isLocked(now)) {
            throw locked();
        }
        if (!passwords.matches(request.password(), user.getPasswordHash())) {
            user.recordFailedLogin(now);
            users.save(user);
            if (user.isLocked(now)) {
                log.warn("Account locked after {} failed logins, user id={}", User.MAX_FAILED_LOGINS, user.getId());
                throw locked();
            }
            throw invalidCredentials();
        }
        // Checked after the password, so a wrong password never reveals that an account is inactive.
        if (!user.isActive()) {
            throw new IdentityException(IdentityException.ACCOUNT_INACTIVE, "This account is deactivated");
        }
        user.recordSuccessfulLogin();
        log.info("User id={} logged in", user.getId());
        return tokens.issue(user);
    }

    private static IdentityException emailTaken() {
        return new IdentityException(IdentityException.EMAIL_TAKEN, "An account with this email already exists");
    }

    private static IdentityException invalidCredentials() {
        return new IdentityException(IdentityException.INVALID_CREDENTIALS, "Email or password is incorrect");
    }

    private static IdentityException locked() {
        return new IdentityException(IdentityException.ACCOUNT_LOCKED,
                "Too many failed logins. Try again in " + User.LOCK_DURATION.toMinutes() + " minutes");
    }

    // The unique key on users.email is named uk_users_email in V1__baseline.sql.
    static boolean isDuplicateEmail(DataIntegrityViolationException e) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains("uk_users_email");
    }
}
