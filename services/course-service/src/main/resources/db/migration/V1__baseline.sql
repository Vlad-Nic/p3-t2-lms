-- =====================================================================
-- course-service V1: baseline for course_db (Module 2)
-- Engine: MySQL 8
-- Rules:
--   * ids are UUIDs, stored as CHAR(36) text such as '3f1c...-...'.
--   * every table has id, created_at, updated_at, created_by, version.
--   * version is for optimistic locking: JPA adds 1 on every update.
--   * NO foreign keys to other services' databases (trainer_id is just a UUID).
-- Never edit this file after it has been merged. Add V2__... instead.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. CATEGORIES: one row per category, for example "Java" or "Cloud".
-- ---------------------------------------------------------------------
CREATE TABLE categories (
    id          CHAR(36)      NOT NULL,
    name        VARCHAR(100)  NOT NULL,
    description VARCHAR(1000) NULL,
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100)  NOT NULL DEFAULT 'system',
    version     BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_categories PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name)
);

-- ---------------------------------------------------------------------
-- 2. COURSES
-- trainer_id: the user's UUID from identity-service. No foreign key,
--             because that table lives in another service's database.
-- category_id: categories is in THIS database, so a foreign key is allowed.
-- category_id and trainer_id may be empty while the course is a DRAFT;
-- the service requires both before publishing (same rule as P2).
-- ---------------------------------------------------------------------
CREATE TABLE courses (
    id           CHAR(36)     NOT NULL,
    trainer_id   CHAR(36)     NULL,
    category_id  CHAR(36)     NULL,
    title        VARCHAR(200) NOT NULL,
    description  TEXT         NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    level        VARCHAR(20)  NULL,
    published_at DATETIME(6)  NULL,
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by   VARCHAR(100) NOT NULL DEFAULT 'system',
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_courses PRIMARY KEY (id),
    CONSTRAINT ck_courses_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT ck_courses_level CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT fk_courses_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

-- The catalogue filters published courses by category (P3-CS-002).
CREATE INDEX idx_courses_status_category ON courses (status, category_id);
-- "My courses" for a trainer.
CREATE INDEX idx_courses_trainer ON courses (trainer_id);
