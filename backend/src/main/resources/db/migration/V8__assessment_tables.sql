-- =========================================================
-- V8: Assessment Tables
-- Module 4: Enrolment & Assessment
-- Engine: MySQL 8 (H2 MODE=MySQL for tests)
-- Rules: soft delete and audit columns on every table.
-- =========================================================

CREATE TABLE assessment (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    course_id          BIGINT       NOT NULL,
    title              VARCHAR(255) NOT NULL,
    description        TEXT,
    status             VARCHAR(255) NOT NULL DEFAULT 'DRAFT',
    passing_percentage INT          NOT NULL DEFAULT 70,

    is_active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by         VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by        VARCHAR(100) NOT NULL DEFAULT 'system',

    CONSTRAINT pk_assessment PRIMARY KEY (id),

    CONSTRAINT chk_assessment_passing_percentage
        CHECK (passing_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_assessment_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED'))
);

CREATE INDEX idx_assessment_course
    ON assessment (course_id);

CREATE INDEX idx_assessment_is_active
    ON assessment (is_active);

-- =========================================================
-- Questions
-- =========================================================

CREATE TABLE question (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    assessment_id  BIGINT       NOT NULL,
    question_text  TEXT         NOT NULL,
    points         INT          NOT NULL DEFAULT 1,
    display_order  INT          NOT NULL,

    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by    VARCHAR(100) NOT NULL DEFAULT 'system',

    CONSTRAINT pk_question PRIMARY KEY (id),

    CONSTRAINT fk_question_assessment
        FOREIGN KEY (assessment_id)
        REFERENCES assessment (id),

    CONSTRAINT chk_question_points
        CHECK (points > 0),

    CONSTRAINT chk_question_display_order
        CHECK (display_order > 0)
);

CREATE INDEX idx_question_assessment
    ON question (assessment_id);

-- =========================================================
-- Question Options
-- =========================================================

CREATE TABLE question_option (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    question_id    BIGINT       NOT NULL,
    option_text    TEXT         NOT NULL,
    is_correct     BOOLEAN      NOT NULL DEFAULT FALSE,
    display_order  INT          NOT NULL,

    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by    VARCHAR(100) NOT NULL DEFAULT 'system',

    CONSTRAINT pk_question_option PRIMARY KEY (id),

    CONSTRAINT fk_option_question
        FOREIGN KEY (question_id)
        REFERENCES question (id),

    CONSTRAINT chk_option_display_order
        CHECK (display_order > 0)
);

CREATE INDEX idx_option_question
    ON question_option (question_id);

-- =========================================================
-- Assessment Attempts
-- =========================================================

CREATE TABLE assessment_attempt (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    assessment_id  BIGINT       NOT NULL,
    enrollment_id  BIGINT       NOT NULL,
    score          INT          NOT NULL,
    max_score      INT          NOT NULL,
    passed         BOOLEAN      NOT NULL,
    submitted_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by    VARCHAR(100) NOT NULL DEFAULT 'system',

    CONSTRAINT pk_assessment_attempt PRIMARY KEY (id),

    CONSTRAINT fk_attempt_assessment
        FOREIGN KEY (assessment_id)
        REFERENCES assessment (id),

    CONSTRAINT fk_attempt_enrollment
        FOREIGN KEY (enrollment_id)
        REFERENCES enrollment (id),

    CONSTRAINT chk_attempt_max_score
        CHECK (max_score > 0),

    CONSTRAINT chk_attempt_score
        CHECK (score BETWEEN 0 AND max_score)
);

CREATE INDEX idx_attempt_assessment
    ON assessment_attempt (assessment_id);

CREATE INDEX idx_attempt_enrollment
    ON assessment_attempt (enrollment_id);

-- =========================================================
-- Attempt Answers
-- =========================================================

CREATE TABLE attempt_answer (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    attempt_id          BIGINT       NOT NULL,
    question_id         BIGINT       NOT NULL,
    selected_option_id  BIGINT       NOT NULL,
    awarded_points      INT          NOT NULL DEFAULT 0,

    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by          VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by         VARCHAR(100) NOT NULL DEFAULT 'system',

    CONSTRAINT pk_attempt_answer PRIMARY KEY (id),

    CONSTRAINT fk_answer_attempt
        FOREIGN KEY (attempt_id)
        REFERENCES assessment_attempt (id),

    CONSTRAINT fk_answer_question
        FOREIGN KEY (question_id)
        REFERENCES question (id),

    CONSTRAINT fk_answer_option
        FOREIGN KEY (selected_option_id)
        REFERENCES question_option (id),

    CONSTRAINT uk_attempt_answer_question
        UNIQUE (attempt_id, question_id),

    CONSTRAINT chk_answer_awarded_points
        CHECK (awarded_points >= 0)
);