-- M4 baseline: MySQL 8.4; database enrollment_db.
-- All IDs are CHAR(36) UUIDs. Cross-service IDs deliberately have no FK.
-- Each core table uses the auditing and optimistic locking columns from ADR 0001.
-- After merge, never modify this file; use a subsequent Flyway migration.

CREATE TABLE enrollments (
    id               CHAR(36)     NOT NULL,
    learner_id       CHAR(36)     NOT NULL,
    course_id        CHAR(36)     NOT NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    rejection_reason VARCHAR(255) NULL,
    requested_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    decided_at       DATETIME(6)  NULL,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by       VARCHAR(100) NOT NULL DEFAULT 'system',
    version          BIGINT       NOT NULL DEFAULT 0,
    -- MySQL replacement for the PostgreSQL partial unique index in the HLD.
    -- Multiple NULL entries are allowed, permitting a new request after rejection/cancellation.
    live_slot TINYINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('PENDING','CONFIRMED','COMPLETED') THEN 1 ELSE NULL END
    ) STORED,
    CONSTRAINT pk_enrollments PRIMARY KEY (id),
    CONSTRAINT uk_enrollments_live UNIQUE (learner_id, course_id, live_slot),
    CONSTRAINT ck_enrollments_status CHECK (status IN ('PENDING','CONFIRMED','REJECTED','COMPLETED','CANCELLED'))
);

CREATE INDEX idx_enrollments_course_status ON enrollments (course_id, status);
CREATE INDEX idx_enrollments_learner_status ON enrollments (learner_id, status);

CREATE TABLE assessments (
    id          CHAR(36)     NOT NULL,
    course_id   CHAR(36)     NOT NULL,
    title       VARCHAR(255) NOT NULL,
    description TEXT         NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    pass_mark   INT          NOT NULL DEFAULT 70,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_assessments PRIMARY KEY (id),
    CONSTRAINT ck_assessments_status CHECK (status IN ('DRAFT','PUBLISHED','CLOSED')),
    CONSTRAINT ck_assessments_pass_mark CHECK (pass_mark BETWEEN 0 AND 100)
);

CREATE INDEX idx_assessments_course_status ON assessments (course_id, status);

CREATE TABLE questions (
    id              CHAR(36)     NOT NULL,
    assessment_id   CHAR(36)     NOT NULL,
    `position`      INT          NOT NULL,
    prompt          TEXT         NOT NULL,
    type            VARCHAR(20)  NOT NULL,
    options         JSON         NOT NULL,
    correct_answers JSON         NOT NULL,
    source          VARCHAR(20)  NOT NULL DEFAULT 'MANUAL',
    status          VARCHAR(20)  NOT NULL DEFAULT 'APPROVED',
    points          INT          NOT NULL DEFAULT 1,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_questions PRIMARY KEY (id),
    CONSTRAINT fk_questions_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id),
    CONSTRAINT ck_questions_position CHECK (`position` > 0),
    CONSTRAINT ck_questions_type CHECK (type IN ('SINGLE_CHOICE','MULTI_CHOICE','TRUE_FALSE')),
    CONSTRAINT ck_questions_source CHECK (source IN ('MANUAL','AI_DRAFT')),
    CONSTRAINT ck_questions_status CHECK (status IN ('DRAFT','APPROVED')),
    CONSTRAINT ck_questions_points CHECK (points > 0),
    CONSTRAINT ck_questions_options CHECK (JSON_TYPE(options) = 'ARRAY'),
    CONSTRAINT ck_questions_correct_answers CHECK (JSON_TYPE(correct_answers) = 'ARRAY')
);

CREATE INDEX idx_questions_assessment_position ON questions (assessment_id, `position`);

CREATE TABLE attempts (
    id             CHAR(36)     NOT NULL,
    assessment_id  CHAR(36)     NOT NULL,
    enrollment_id   CHAR(36)     NOT NULL,
    learner_id     CHAR(36)     NOT NULL,
    score          INT          NOT NULL,
    max_score      INT          NOT NULL,
    passed         BOOLEAN      NOT NULL,
    answers        JSON         NOT NULL,
    submitted_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by     VARCHAR(100) NOT NULL DEFAULT 'system',
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_attempts PRIMARY KEY (id),
    CONSTRAINT fk_attempts_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id),
    CONSTRAINT fk_attempts_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (id),
    CONSTRAINT ck_attempts_max_score CHECK (max_score > 0),
    CONSTRAINT ck_attempts_score CHECK (score BETWEEN 0 AND max_score),
    CONSTRAINT ck_attempts_answers CHECK (JSON_TYPE(answers) = 'ARRAY')
);

CREATE INDEX idx_attempts_enrollment ON attempts (enrollment_id);
CREATE INDEX idx_attempts_assessment ON attempts (assessment_id);
CREATE INDEX idx_attempts_learner_submitted ON attempts (learner_id, submitted_at);
