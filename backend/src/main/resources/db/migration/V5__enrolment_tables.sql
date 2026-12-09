-- =====================================================================
-- V5: Enrollment Tables
-- Engine: MySQL 8 (also runs on H2 in MODE=MySQL for tests)
-- Rules: soft delete via is_active, audit columns on every table.
-- =====================================================================

CREATE TABLE enrollment (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    learner_id  BIGINT       NOT NULL,
    course_id   BIGINT       NOT NULL,
    status      VARCHAR(255) NOT NULL DEFAULT 'ACTIVE',
    enrolled_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by VARCHAR(100) NOT NULL DEFAULT 'system',

    CONSTRAINT pk_enrollment PRIMARY KEY (id),
    CONSTRAINT uk_enrollment_learner_course
        UNIQUE (learner_id, course_id),

    CONSTRAINT fk_enrollment_learner
        FOREIGN KEY (learner_id) REFERENCES users (id)
);

CREATE INDEX idx_enrollment_course
    ON enrollment (course_id);

CREATE INDEX idx_enrollment_is_active
    ON enrollment (is_active);