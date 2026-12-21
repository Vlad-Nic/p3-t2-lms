package com.syskan.lms.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

// Plain unit tests (no Spring, no database): the identity rules live in User itself.
// TDD: written before User. The P2 rules are kept (characterization): lowercase email,
// LEARNER on register, no self-deactivation, no removing your own ADMIN role.
class UserTest {

    private static final Role ADMIN = new Role(RoleName.ADMIN, "Admin");
    private static final Role TRAINER = new Role(RoleName.TRAINER, "Trainer");
    private static final Role LEARNER = new Role(RoleName.LEARNER, "Learner");
    private static final Instant NOW = Instant.parse("2026-12-18T15:00:00Z");

    // ----- creation -----

    @Test
    void newUserIsActiveLearnerWithNormalisedEmail() {
        User user = learner();

        assertThat(user.getId()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("ana@example.com");
        assertThat(user.getPasswordHash()).isEqualTo("hash");
        assertThat(user.getFirstName()).isEqualTo("Ana");
        assertThat(user.getLastName()).isEqualTo("Lima");
        assertThat(user.getPhone()).isNull();
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isActive()).isTrue();
        assertThat(user.roleNames()).containsExactly(RoleName.LEARNER);
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        assertThat(user.getCreatedBy()).isEqualTo(BaseEntity.SYSTEM);
        assertThat(user.getVersion()).isNull();
    }

    @Test
    void emailIsTrimmedAndLowercased() {
        assertThat(User.normaliseEmail("  Ana@Example.COM ")).isEqualTo("ana@example.com");
    }

    @Test
    void requiredFieldsAreChecked() {
        assertThatThrownBy(() -> User.registerLearner(null, "hash", "Ana", "Lima", LEARNER))
                .isInstanceOf(NullPointerException.class).hasMessage("email is required");
        assertThatThrownBy(() -> User.registerLearner("a@x.com", null, "Ana", "Lima", LEARNER))
                .isInstanceOf(NullPointerException.class).hasMessage("passwordHash is required");
        assertThatThrownBy(() -> User.registerLearner("a@x.com", "hash", null, "Lima", LEARNER))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("firstName is required");
        assertThatThrownBy(() -> User.registerLearner("a@x.com", "hash", "Ana", "  ", LEARNER))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("lastName is required");
        assertThatThrownBy(() -> User.registerLearner("a@x.com", "hash", "Ana", "Lima", null))
                .isInstanceOf(NullPointerException.class).hasMessage("learnerRole is required");
        assertThatThrownBy(() -> User.registerLearner("a@x.com", "hash", "Ana", "Lima", ADMIN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Self-registration can only give the LEARNER role");
    }

    // ----- profile -----

    @Test
    void profileUpdateTrimsNamesAndPhone() {
        User user = learner();

        user.updateProfile(" Ana Maria ", " Lima ", " 555-0100 ");

        assertThat(user.getFirstName()).isEqualTo("Ana Maria");
        assertThat(user.getLastName()).isEqualTo("Lima");
        assertThat(user.getPhone()).isEqualTo("555-0100");
    }

    @Test
    void blankOrMissingPhoneIsStoredAsNull() {
        User user = learner();
        user.updateProfile("Ana", "Lima", "555-0100");

        user.updateProfile("Ana", "Lima", "   ");
        assertThat(user.getPhone()).isNull();

        user.updateProfile("Ana", "Lima", "555-0100");
        user.updateProfile("Ana", "Lima", null);
        assertThat(user.getPhone()).isNull();
    }

    // ----- status -----

    @Test
    void adminCanDeactivateAndReactivateSomeoneElse() {
        User user = learner();
        UUID admin = UUID.randomUUID();

        assertThat(user.changeStatus(UserStatus.INACTIVE, admin)).isTrue();
        assertThat(user.isActive()).isFalse();

        assertThat(user.changeStatus(UserStatus.ACTIVE, admin)).isTrue();
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void settingTheSameStatusIsNotAChange() {
        User user = learner();

        assertThat(user.changeStatus(UserStatus.ACTIVE, UUID.randomUUID())).isFalse();
    }

    @Test
    void adminCannotDeactivateThemselves() {
        User admin = learner();

        assertThatThrownBy(() -> admin.changeStatus(UserStatus.INACTIVE, admin.getId()))
                .isInstanceOf(IdentityException.class)
                .hasMessage("You cannot deactivate your own account")
                .extracting("code").isEqualTo(IdentityException.CANNOT_DEACTIVATE_SELF);
        assertThat(admin.isActive()).isTrue();
    }

    @Test
    void adminMayStillSetThemselvesActive() {
        User admin = learner();

        assertThat(admin.changeStatus(UserStatus.ACTIVE, admin.getId())).isFalse();
    }

    @Test
    void statusIsRequired() {
        User user = learner();

        assertThatThrownBy(() -> user.changeStatus(null, UUID.randomUUID()))
                .isInstanceOf(NullPointerException.class).hasMessage("status is required");
    }

    // ----- lockout -----

    @Test
    void fourWrongPasswordsDoNotLock() {
        User user = learner();

        for (int i = 0; i < 4; i++) {
            user.recordFailedLogin(NOW);
        }

        assertThat(user.getFailedLoginAttempts()).isEqualTo(4);
        assertThat(user.isLocked(NOW)).isFalse();
    }

    @Test
    void fifthWrongPasswordLocksForFifteenMinutes() {
        User user = learner();

        for (int i = 0; i < User.MAX_FAILED_LOGINS; i++) {
            user.recordFailedLogin(NOW);
        }

        assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(User.LOCK_DURATION));
        assertThat(user.isLocked(NOW)).isTrue();
        assertThat(user.isLocked(NOW.plusSeconds(14 * 60 + 59))).isTrue();
        // The lock ends exactly at locked_until.
        assertThat(user.isLocked(NOW.plus(User.LOCK_DURATION))).isFalse();
        // The count starts over, so the next 5 failures lock again.
        assertThat(user.getFailedLoginAttempts()).isZero();
    }

    @Test
    void successfulLoginClearsTheCountAndTheLock() {
        User user = learner();
        for (int i = 0; i < User.MAX_FAILED_LOGINS; i++) {
            user.recordFailedLogin(NOW);
        }
        user.recordFailedLogin(NOW);

        user.recordSuccessfulLogin();

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        assertThat(user.isLocked(NOW)).isFalse();
    }

    // ----- roles -----

    @Test
    void adminCanReplaceSomeoneElsesRoles() {
        User user = learner();
        UUID admin = UUID.randomUUID();

        assertThat(user.replaceRoles(List.of(TRAINER, ADMIN), admin)).isTrue();

        assertThat(user.roleNames()).containsExactlyInAnyOrder(RoleName.TRAINER, RoleName.ADMIN);
    }

    @Test
    void sameRolesAgainIsNotAChange() {
        User user = learner();

        assertThat(user.replaceRoles(List.of(LEARNER), UUID.randomUUID())).isFalse();
        assertThat(user.roleNames()).containsExactly(RoleName.LEARNER);
    }

    @Test
    void duplicateRolesInTheRequestAreAddedOnce() {
        User user = learner();

        user.replaceRoles(List.of(TRAINER, TRAINER), UUID.randomUUID());

        assertThat(user.roleNames()).containsExactly(RoleName.TRAINER);
    }

    @Test
    void onlyRemovingARoleIsAChange() {
        User user = learner();
        user.replaceRoles(List.of(LEARNER, TRAINER), null);

        assertThat(user.replaceRoles(List.of(TRAINER), UUID.randomUUID())).isTrue();
        assertThat(user.roleNames()).containsExactly(RoleName.TRAINER);
    }

    @Test
    void aUserNeedsAtLeastOneRole() {
        User user = learner();

        assertThatThrownBy(() -> user.replaceRoles(List.of(), UUID.randomUUID()))
                .isInstanceOf(IdentityException.class)
                .extracting("code").isEqualTo(IdentityException.ROLES_REQUIRED);
        assertThatThrownBy(() -> user.replaceRoles(null, UUID.randomUUID()))
                .isInstanceOf(NullPointerException.class);
        assertThat(user.roleNames()).containsExactly(RoleName.LEARNER);
    }

    @Test
    void adminCannotRemoveTheirOwnAdminRole() {
        User admin = learner();
        admin.replaceRoles(List.of(ADMIN), null);

        assertThatThrownBy(() -> admin.replaceRoles(List.of(TRAINER), admin.getId()))
                .isInstanceOf(IdentityException.class)
                .hasMessage("You cannot remove your own ADMIN role")
                .extracting("code").isEqualTo(IdentityException.CANNOT_REMOVE_OWN_ADMIN);
        assertThat(admin.roleNames()).containsExactly(RoleName.ADMIN);
    }

    @Test
    void adminCanAddRolesToThemselvesWhileKeepingAdmin() {
        User admin = learner();
        admin.replaceRoles(List.of(ADMIN), null);

        assertThat(admin.replaceRoles(List.of(ADMIN, TRAINER), admin.getId())).isTrue();
        assertThat(admin.roleNames()).containsExactlyInAnyOrder(RoleName.ADMIN, RoleName.TRAINER);
    }

    @Test
    void roleNameIsRequired() {
        assertThatThrownBy(() -> new Role(null, "x"))
                .isInstanceOf(NullPointerException.class).hasMessage("name is required");
        assertThat(TRAINER.getDescription()).isEqualTo("Trainer");
    }

    private static User learner() {
        return User.registerLearner(" Ana@Example.com ", "hash", " Ana ", " Lima ", LEARNER);
    }
}
