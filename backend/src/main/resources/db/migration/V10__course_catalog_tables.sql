-- =====================================================================
-- V10: Course & Curriculum tables (Module 2 - owner: Elizabeth Amin)
-- Engine: MySQL 8 (also runs on H2 in MODE=MySQL for tests)
-- Rules: same style as V2/V5/V8 - BIGINT AUTO_INCREMENT ids,
--        soft delete via is_active, audit columns on every table, 3NF.
-- Never edit this file after it has been merged. Add V10_1__... instead.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. COURSE_CATEGORIES
-- One row per category (for example "Java", "Cloud").
-- ---------------------------------------------------------------------
CREATE TABLE course_categories (
                                   id          BIGINT        NOT NULL AUTO_INCREMENT,
                                   name        VARCHAR(100)  NOT NULL,
                                   description VARCHAR(1000) NULL,
                                   is_active   BOOLEAN       NOT NULL DEFAULT TRUE,
                                   created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   created_by  VARCHAR(100)  NOT NULL DEFAULT 'system',
                                   modified_at DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   modified_by VARCHAR(100)  NOT NULL DEFAULT 'system',
                                   CONSTRAINT pk_course_categories PRIMARY KEY (id),
    -- A soft-deleted category keeps its name; the service reactivates it
    -- instead of inserting a second row with the same name.
                                   CONSTRAINT uk_course_categories_name UNIQUE (name)
);

-- ---------------------------------------------------------------------
-- 2. COURSES
-- category_id and trainer_id may be empty while the course is a DRAFT;
-- the service requires both before publishing.
-- ---------------------------------------------------------------------
CREATE TABLE courses (
                         id          BIGINT       NOT NULL AUTO_INCREMENT,
                         title       VARCHAR(200) NOT NULL,
                         description TEXT         NOT NULL,
                         category_id BIGINT       NULL,
                         trainer_id  BIGINT       NULL,
                         status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
                         is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
                         created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                         created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
                         modified_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                         modified_by VARCHAR(100) NOT NULL DEFAULT 'system',
                         CONSTRAINT pk_courses PRIMARY KEY (id),
                         CONSTRAINT ck_courses_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
                         CONSTRAINT fk_courses_category FOREIGN KEY (category_id) REFERENCES course_categories (id),
    -- The FK only proves the user exists. The TRAINER role is checked in the service.
                         CONSTRAINT fk_courses_trainer FOREIGN KEY (trainer_id) REFERENCES users (id)
);

CREATE INDEX idx_courses_status_active ON courses (status, is_active);
CREATE INDEX idx_courses_category ON courses (category_id);
CREATE INDEX idx_courses_trainer ON courses (trainer_id);

-- ---------------------------------------------------------------------
-- 3. COURSE_OBJECTIVES
-- Ordered learning objectives; one row per objective (no lists in a column).
-- ---------------------------------------------------------------------
CREATE TABLE course_objectives (
                                   id             BIGINT        NOT NULL AUTO_INCREMENT,
                                   course_id      BIGINT        NOT NULL,
                                   position       INT           NOT NULL,
                                   objective_text VARCHAR(1000) NOT NULL,
                                   is_active      BOOLEAN       NOT NULL DEFAULT TRUE,
                                   created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   created_by     VARCHAR(100)  NOT NULL DEFAULT 'system',
                                   modified_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   modified_by    VARCHAR(100)  NOT NULL DEFAULT 'system',
                                   CONSTRAINT pk_course_objectives PRIMARY KEY (id),
                                   CONSTRAINT ck_course_objectives_position CHECK (position > 0),
                                   CONSTRAINT fk_course_objectives_course FOREIGN KEY (course_id) REFERENCES courses (id)
);

-- The service keeps active positions 1..N without gaps or duplicates.
CREATE INDEX idx_course_objectives_course_position ON course_objectives (course_id, position);

-- ---------------------------------------------------------------------
-- 4. COURSE_PREREQUISITES
-- "course_id requires prerequisite_course_id". Removing a link sets
-- is_active = FALSE; re-adding it reactivates the same row.
-- ---------------------------------------------------------------------
CREATE TABLE course_prerequisites (
                                      id                     BIGINT       NOT NULL AUTO_INCREMENT,
                                      course_id              BIGINT       NOT NULL,
                                      prerequisite_course_id BIGINT       NOT NULL,
                                      is_active              BOOLEAN      NOT NULL DEFAULT TRUE,
                                      created_at             DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                      created_by             VARCHAR(100) NOT NULL DEFAULT 'system',
                                      modified_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                      modified_by            VARCHAR(100) NOT NULL DEFAULT 'system',
                                      CONSTRAINT pk_course_prerequisites PRIMARY KEY (id),
                                      CONSTRAINT uk_course_prerequisites_pair UNIQUE (course_id, prerequisite_course_id),
    -- A course cannot require itself. Longer cycles (A -> B -> A) are blocked in the service.
                                      CONSTRAINT ck_course_prerequisites_not_self CHECK (course_id <> prerequisite_course_id),
                                      CONSTRAINT fk_course_prerequisites_course FOREIGN KEY (course_id) REFERENCES courses (id),
                                      CONSTRAINT fk_course_prerequisites_required FOREIGN KEY (prerequisite_course_id) REFERENCES courses (id)
);

CREATE INDEX idx_course_prerequisites_required ON course_prerequisites (prerequisite_course_id);
