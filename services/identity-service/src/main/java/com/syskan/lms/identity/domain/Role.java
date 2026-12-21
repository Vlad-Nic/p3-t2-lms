package com.syskan.lms.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// One of the three roles seeded by V1. Read-only reference data in practice.
@Entity
@Table(name = "roles")
public class Role extends BaseEntity {

    // VARCHAR matches the V1 column; without it Hibernate expects a MySQL ENUM and validation fails.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, unique = true, length = 20)
    private RoleName name;

    @Column(length = 255)
    private String description;

    protected Role() {
    }

    public Role(RoleName name, String description) {
        this.name = Objects.requireNonNull(name, "name is required");
        this.description = description;
    }

    public RoleName getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }
}
