package com.syskan.lms.identity.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

// Links a user to a role (user_roles). Only User creates and removes these rows,
// so the "which roles does this user have" rule lives in one place.
@Entity
@Table(name = "user_roles")
public class UserRole extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false, updatable = false)
    private Role role;

    protected UserRole() {
    }

    UserRole(User user, Role role, String createdBy) {
        super(createdBy);
        this.user = Objects.requireNonNull(user, "user is required");
        this.role = Objects.requireNonNull(role, "role is required");
    }

    public User getUser() {
        return user;
    }

    public Role getRole() {
        return role;
    }
}
