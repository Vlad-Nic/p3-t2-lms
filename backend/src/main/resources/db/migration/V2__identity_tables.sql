-- Placeholder migration: identity_tables.
-- Add your actual SQL before enabling Flyway.
-- =====================================================================
-- V2: Identity, Users & Roles (Module 1 - owner: Kervin Benoit)
-- Engine: MySQL 8 (also runs on H2 in MODE=MySQL for tests)
-- Rules: soft delete via is_active, audit columns on every table,
--        3NF (roles in their own table, user-role link in user_roles).
-- Never edit this file after it has been merged. Add V2_1__..., V2_2__... instead.
-- =====================================================================

CREATE TABLE roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(30)  NOT NULL,
    description VARCHAR(255) NULL,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name)
);

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    phone         VARCHAR(20)  NULL,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by    VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by   VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE INDEX idx_users_is_active ON users (is_active);

CREATE TABLE user_roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    role_id     BIGINT       NOT NULL,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_user_roles PRIMARY KEY (id),
    CONSTRAINT uk_user_roles_user_role UNIQUE (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

CREATE INDEX idx_user_roles_role ON user_roles (role_id);

-- Reference data every environment needs (dev, test, stage, prod).
INSERT INTO roles (name, description) VALUES
    ('ADMIN',   'Manages users, roles, course approval and reports'),
    ('TRAINER', 'Creates and maintains courses, content and assessments'),
    ('LEARNER', 'Enrols in courses, studies content and submits assessments');