package com.syskan.lms.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.syskan.lms.identity.domain.IdentityException;
import com.syskan.lms.identity.domain.Role;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.domain.UserStatus;
import com.syskan.lms.identity.infrastructure.RoleRepository;
import com.syskan.lms.identity.infrastructure.UserRepository;
import com.syskan.lms.identity.security.TokenService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

// TDD: register and login rules, with the repositories, bcrypt and the token service mocked.
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T15:00:00Z");
    private static final Role LEARNER = new Role(RoleName.LEARNER, "Learner");
    private static final TokenResponse TOKEN = new TokenResponse("signed.jwt.value", "Bearer", 900, null);

    @Mock
    private UserRepository users;
    @Mock
    private RoleRepository roles;
    @Mock
    private PasswordEncoder passwords;
    @Mock
    private TokenService tokens;

    private AuthService service;

    @BeforeEach
    void setUp() {
        // Also used by the constructor for the dummy hash.
        when(passwords.encode(anyString())).thenReturn("bcrypt-hash");
        service = new AuthService(users, roles, passwords, tokens, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    // ----- register -----

    @Test
    void registerCreatesALearnerWithAHashedPasswordAndLowercaseEmail() {
        when(users.existsByEmail("ana@example.com")).thenReturn(false);
        when(roles.findByName(RoleName.LEARNER)).thenReturn(Optional.of(LEARNER));

        UserResponse created = service.register(new RegisterRequest(" Ana@Example.com ", "s3cret-pass", "Ana", "Lima"));

        assertThat(created.email()).isEqualTo("ana@example.com");
        assertThat(created.roles()).containsExactly(RoleName.LEARNER);
        assertThat(created.status()).isEqualTo(UserStatus.ACTIVE);
        verify(passwords).encode("s3cret-pass");
        verify(users).saveAndFlush(any(User.class));
    }

    @Test
    void registerWithATakenEmailIsAConflict() {
        when(users.existsByEmail("ana@example.com")).thenReturn(true);

        assertCode(() -> service.register(new RegisterRequest("ana@example.com", "s3cret-pass", "Ana", "Lima")),
                IdentityException.EMAIL_TAKEN);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void sameEmailRegisteredAtTheSameMomentIsStillAConflict() {
        when(users.existsByEmail("ana@example.com")).thenReturn(false);
        when(roles.findByName(RoleName.LEARNER)).thenReturn(Optional.of(LEARNER));
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("uk_users_email"));

        assertCode(() -> service.register(new RegisterRequest("ana@example.com", "s3cret-pass", "Ana", "Lima")),
                IdentityException.EMAIL_TAKEN);
    }

    @Test
    void otherDatabaseErrorsAreNotReportedAsADuplicateEmail() {
        when(users.existsByEmail("ana@example.com")).thenReturn(false);
        when(roles.findByName(RoleName.LEARNER)).thenReturn(Optional.of(LEARNER));
        DataIntegrityViolationException other = new DataIntegrityViolationException("chk_users_status");
        when(users.saveAndFlush(any(User.class))).thenThrow(other);

        assertThatThrownBy(() -> service.register(new RegisterRequest("ana@example.com", "s3cret-pass", "Ana", "Lima")))
                .isSameAs(other);
    }

    @Test
    void onlyTheEmailUniqueKeyCountsAsADuplicateEmail() {
        assertThat(AuthService.isDuplicateEmail(new DataIntegrityViolationException(
                "Duplicate entry 'a@b.c' for key 'users.uk_users_email'"))).isTrue();
        assertThat(AuthService.isDuplicateEmail(new DataIntegrityViolationException("fk_user_roles_user"))).isFalse();
        assertThat(AuthService.isDuplicateEmail(new DataIntegrityViolationException(null))).isFalse();
    }

    @Test
    void passwordMustFitInBcrypts72Bytes() {
        // é is 2 bytes in UTF-8: 36 of them = 72 bytes (ok), 37 = 74 bytes (too long).
        assertThat(new RegisterRequest("a@b.c", "é".repeat(36), "A", "L").isPasswordWithinBcryptLimit()).isTrue();
        assertThat(new RegisterRequest("a@b.c", "é".repeat(37), "A", "L").isPasswordWithinBcryptLimit()).isFalse();
        // A missing password is reported by @NotBlank, not here.
        assertThat(new RegisterRequest("a@b.c", null, "A", "L").isPasswordWithinBcryptLimit()).isTrue();
    }

    @Test
    void registerFailsLoudlyIfTheLearnerRoleIsMissing() {
        when(users.existsByEmail("ana@example.com")).thenReturn(false);
        when(roles.findByName(RoleName.LEARNER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(new RegisterRequest("ana@example.com", "s3cret-pass", "Ana", "Lima")))
                .isInstanceOf(IllegalStateException.class);
    }

    // ----- login -----

    @Test
    void correctPasswordReturnsATokenAndClearsFailedLogins() {
        User user = user();
        user.recordFailedLogin(NOW);
        when(users.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(passwords.matches("s3cret-pass", "stored-hash")).thenReturn(true);
        when(tokens.issue(user)).thenReturn(TOKEN);

        TokenResponse response = service.login(new LoginRequest("ANA@example.com", "s3cret-pass"));

        assertThat(response).isEqualTo(TOKEN);
        assertThat(user.getFailedLoginAttempts()).isZero();
    }

    @Test
    void unknownEmailGetsTheSameAnswerAsAWrongPasswordAndStillChecksAHash() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertCode(() -> service.login(new LoginRequest("nobody@example.com", "whatever1")),
                IdentityException.INVALID_CREDENTIALS);
        verify(passwords).matches(eq("whatever1"), any());
        verify(tokens, never()).issue(any());
    }

    @Test
    void wrongPasswordCountsAFailedLogin() {
        User user = user();
        when(users.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(passwords.matches("wrong-pass", "stored-hash")).thenReturn(false);

        assertCode(() -> service.login(new LoginRequest("ana@example.com", "wrong-pass")),
                IdentityException.INVALID_CREDENTIALS);
        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
        verify(users).save(user);
        verify(tokens, never()).issue(any());
    }

    @Test
    void fifthWrongPasswordLocksTheAccount() {
        User user = user();
        for (int i = 0; i < User.MAX_FAILED_LOGINS - 1; i++) {
            user.recordFailedLogin(NOW);
        }
        when(users.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(passwords.matches("wrong-pass", "stored-hash")).thenReturn(false);

        assertCode(() -> service.login(new LoginRequest("ana@example.com", "wrong-pass")),
                IdentityException.ACCOUNT_LOCKED);
        assertThat(user.isLocked(NOW)).isTrue();
    }

    @Test
    void lockedAccountIsRefusedWithoutCheckingThePassword() {
        User user = user();
        for (int i = 0; i < User.MAX_FAILED_LOGINS; i++) {
            user.recordFailedLogin(NOW);
        }
        when(users.findByEmail("ana@example.com")).thenReturn(Optional.of(user));

        assertCode(() -> service.login(new LoginRequest("ana@example.com", "s3cret-pass")),
                IdentityException.ACCOUNT_LOCKED);
        verify(passwords, never()).matches(any(), any());
    }

    @Test
    void inactiveAccountGetsNoTokenEvenWithTheRightPassword() {
        User user = user();
        user.changeStatus(UserStatus.INACTIVE, UUID.randomUUID());
        when(users.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(passwords.matches("s3cret-pass", "stored-hash")).thenReturn(true);

        assertCode(() -> service.login(new LoginRequest("ana@example.com", "s3cret-pass")),
                IdentityException.ACCOUNT_INACTIVE);
        verify(tokens, never()).issue(any());
    }

    @Test
    void requestsNeverPrintThePassword() {
        assertThat(new RegisterRequest("ana@example.com", "s3cret-pass", "Ana", "Lima").toString())
                .contains("ana@example.com").doesNotContain("s3cret-pass");
        assertThat(new LoginRequest("ana@example.com", "s3cret-pass").toString())
                .contains("ana@example.com").doesNotContain("s3cret-pass");
    }

    private static User user() {
        return User.registerLearner("ana@example.com", "stored-hash", "Ana", "Lima", LEARNER);
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String code) {
        assertThatThrownBy(call).isInstanceOf(IdentityException.class).extracting("code").isEqualTo(code);
    }
}
