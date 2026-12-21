-- =====================================================================
-- identity-service V1: baseline for identity_db (Module 1)
-- Engine: MySQL 8.4. Follows ADR 0001:
--   * ids are UUIDs stored as CHAR(36);
--   * every table has id, created_at, updated_at, created_by, version;
--   * times are UTC, DATETIME(6);
--   * foreign keys only between tables of THIS database.
-- Other services keep a user's UUID; they never point a foreign key at users.
-- Never edit this file after it has been merged. Add V2__... instead.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. ROLES: reference data, the three LMS roles (seeded below).
-- ---------------------------------------------------------------------
CREATE TABLE roles (
    id          CHAR(36)     NOT NULL,
    name        VARCHAR(20)  NOT NULL,
    description VARCHAR(255) NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name),
    CONSTRAINT ck_roles_name CHECK (name IN ('ADMIN', 'TRAINER', 'LEARNER'))
);

-- ---------------------------------------------------------------------
-- 2. USERS
-- email is stored lowercased by the app; the unique key stops duplicates.
-- status replaces P2's is_active: ACTIVE users can log in, INACTIVE cannot (FR-005).
-- failed_login_attempts / locked_until: 5 wrong passwords lock the account for 15 minutes.
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id                    CHAR(36)     NOT NULL,
    email                 VARCHAR(255) NOT NULL,
    password_hash         VARCHAR(100) NOT NULL,
    first_name            VARCHAR(100) NOT NULL,
    last_name             VARCHAR(100) NOT NULL,
    phone                 VARCHAR(20)  NULL,
    status                VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    failed_login_attempts INT          NOT NULL DEFAULT 0,
    locked_until          DATETIME(6)  NULL,
    created_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by            VARCHAR(100) NOT NULL DEFAULT 'system',
    version               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_users_failed_logins CHECK (failed_login_attempts >= 0)
);

CREATE INDEX idx_users_status ON users (status);

-- ---------------------------------------------------------------------
-- 3. USER_ROLES: which roles a user has. Removing a role deletes the row;
--    the history of role changes lives in audit_log (NFR-017).
-- ---------------------------------------------------------------------
CREATE TABLE user_roles (
    id         CHAR(36)     NOT NULL,
    user_id    CHAR(36)     NOT NULL,
    role_id    CHAR(36)     NOT NULL,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_user_roles PRIMARY KEY (id),
    CONSTRAINT uk_user_roles_user_role UNIQUE (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

CREATE INDEX idx_user_roles_role ON user_roles (role_id);

-- ---------------------------------------------------------------------
-- 4. REFRESH_TOKENS (used from PR 4): 7-day tokens, stored ONLY as a SHA-256 hash
--    (64 hex characters), never the raw token. Rotation: each use revokes the token
--    and points replaced_by at the new one; family_id groups one login's chain,
--    so reuse of an old token can revoke the whole family.
-- ---------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id          CHAR(36)     NOT NULL,
    user_id     CHAR(36)     NOT NULL,
    token_hash  CHAR(64)     NOT NULL,
    family_id   CHAR(36)     NOT NULL,
    expires_at  DATETIME(6)  NOT NULL,
    revoked_at  DATETIME(6)  NULL,
    replaced_by CHAR(36)     NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family ON refresh_tokens (family_id);

-- ---------------------------------------------------------------------
-- 5. AUDIT_LOG (used from PR 3): one row per role or status change (NFR-017).
--    actor_id = the admin who acted; target_user_id = the user changed.
--    No foreign keys on purpose: audit rows must outlive anything they mention.
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id             CHAR(36)     NOT NULL,
    action         VARCHAR(50)  NOT NULL,
    actor_id       CHAR(36)     NOT NULL,
    target_user_id CHAR(36)     NOT NULL,
    old_value      VARCHAR(255) NULL,
    new_value      VARCHAR(255) NULL,
    occurred_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(100) NOT NULL DEFAULT 'system',
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_audit_log PRIMARY KEY (id),
    CONSTRAINT ck_audit_log_action CHECK (action IN ('ROLES_CHANGED', 'STATUS_CHANGED'))
);

CREATE INDEX idx_audit_log_target ON audit_log (target_user_id, occurred_at);

-- ---------------------------------------------------------------------
-- Reference data every environment needs. Fixed UUIDs so seeds and tests can use them.
-- ---------------------------------------------------------------------
INSERT INTO roles (id, name, description) VALUES
    ('00000000-0000-0000-0000-000000000001', 'ADMIN',   'Manages users, roles, review moderation and reports'),
    ('00000000-0000-0000-0000-000000000002', 'TRAINER', 'Creates and maintains courses, content and assessments'),
    ('00000000-0000-0000-0000-000000000003', 'LEARNER', 'Enrolls in courses, studies content and submits assessments');
