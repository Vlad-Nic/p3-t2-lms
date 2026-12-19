package com.syskan.lms.identity.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// A person who can log in (users table). Never returned from an API directly; DTOs come in PR 2.
// The identity rules live here, so no caller can skip them:
//   * the email is stored trimmed and lowercased (same as P2);
//   * 5 wrong passwords in a row lock the account for 15 minutes (design §4.9);
//   * an admin cannot deactivate themselves or remove their own ADMIN role (same as P2);
//   * a user always keeps at least one role.
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    public static final int MAX_FAILED_LOGINS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    // BCrypt (cost 12) hash from PR 2. Never the raw password, never logged.
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    // The user owns its role links: saving the user saves them, and a link removed
    // from this set is deleted (orphanRemoval).
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Set<UserRole> roles = new HashSet<>();

    protected User() {
    }

    private User(String email, String passwordHash, String firstName, String lastName, Role firstRole) {
        this.email = normaliseEmail(email);
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash is required");
        this.firstName = requireText(firstName, "firstName");
        this.lastName = requireText(lastName, "lastName");
        roles.add(new UserRole(this, firstRole, SYSTEM));
    }

    // Self-registration (FR-001) is the only way to create a user, and it can only ever
    // give LEARNER (review request on PR 1). Other roles are granted later by an admin.
    public static User registerLearner(String email, String passwordHash, String firstName, String lastName,
                                       Role learnerRole) {
        Objects.requireNonNull(learnerRole, "learnerRole is required");
        if (learnerRole.getName() != RoleName.LEARNER) {
            throw new IllegalArgumentException("Self-registration can only give the LEARNER role");
        }
        return new User(email, passwordHash, firstName, lastName, learnerRole);
    }

    // Trimmed and lowercased, so "Ana@X.com " and "ana@x.com" are the same account.
    public static String normaliseEmail(String email) {
        return Objects.requireNonNull(email, "email is required").trim().toLowerCase(Locale.ROOT);
    }

    // ----- profile (FR-003) -----

    public void updateProfile(String firstName, String lastName, String phone) {
        this.firstName = requireText(firstName, "firstName");
        this.lastName = requireText(lastName, "lastName");
        this.phone = phone == null || phone.isBlank() ? null : phone.trim();
    }

    // ----- status (FR-005) -----

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    // Returns true if the status really changed, so the service only audits real changes.
    public boolean changeStatus(UserStatus newStatus, UUID actorId) {
        Objects.requireNonNull(newStatus, "status is required");
        if (newStatus == UserStatus.INACTIVE && getId().equals(actorId)) {
            throw new IdentityException(IdentityException.CANNOT_DEACTIVATE_SELF,
                    "You cannot deactivate your own account");
        }
        if (status == newStatus) {
            return false;
        }
        status = newStatus;
        return true;
    }

    // ----- lockout (design §4.9) -----

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    // Call after a wrong password. The 5th failure in a row locks the account and starts a new count.
    public void recordFailedLogin(Instant now) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= MAX_FAILED_LOGINS) {
            lockedUntil = micros(now.plus(LOCK_DURATION));
            failedLoginAttempts = 0;
        }
    }

    // Call after a correct password: the count and any old lock are cleared.
    public void recordSuccessfulLogin() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }

    // ----- roles (FR-004) -----

    public Set<RoleName> roleNames() {
        Set<RoleName> names = EnumSet.noneOf(RoleName.class);
        for (UserRole link : roles) {
            names.add(link.getRole().getName());
        }
        return names;
    }

    // Replaces the user's roles with exactly these. Returns true if anything changed.
    // Only adds what is missing and removes what is unwanted, so the same role is never
    // deleted and re-inserted in one flush (that would break uk_user_roles_user_role).
    public boolean replaceRoles(Collection<Role> wanted, UUID actorId) {
        Objects.requireNonNull(wanted, "roles are required");
        if (wanted.isEmpty()) {
            throw new IdentityException(IdentityException.ROLES_REQUIRED, "A user needs at least one role");
        }
        Set<RoleName> wantedNames = EnumSet.noneOf(RoleName.class);
        for (Role role : wanted) {
            wantedNames.add(role.getName());
        }
        if (getId().equals(actorId) && !wantedNames.contains(RoleName.ADMIN)) {
            throw new IdentityException(IdentityException.CANNOT_REMOVE_OWN_ADMIN,
                    "You cannot remove your own ADMIN role");
        }
        Set<RoleName> before = roleNames();
        boolean changed = roles.removeIf(link -> !wantedNames.contains(link.getRole().getName()));
        String by = actorId == null ? SYSTEM : actorId.toString();
        for (Role role : wanted) {
            if (!before.contains(role.getName())) {
                roles.add(new UserRole(this, role, by));
                before.add(role.getName());
                changed = true;
            }
        }
        return changed;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    // ----- getters -----

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public UserStatus getStatus() {
        return status;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
