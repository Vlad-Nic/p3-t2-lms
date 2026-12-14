-- =====================================================================
-- content-service V1: baseline for content_db (Module 3)
-- Engine: MySQL 8
--
-- UUIDs: CHAR(36), stored as standard UUID strings.
-- Timestamps: DATETIME(6).
-- Common audit fields: created_at, updated_at, created_by, version.
-- No foreign keys to other services' databases.
-- =====================================================================


-- ---------------------------------------------------------------------
-- 1. COURSE_REF
-- Local projection of courses from course-service.
--
-- course_id is the external course UUID and the primary key.
-- ---------------------------------------------------------------------

CREATE TABLE course_ref (
    course_id  CHAR(36)      NOT NULL,
    status     VARCHAR(32)   NOT NULL,
    synced_at  DATETIME(6)   NOT NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                           ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    version    BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_course_ref PRIMARY KEY (course_id),
    CONSTRAINT ck_course_ref_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);


-- ---------------------------------------------------------------------
-- 2. COURSE_MODULE
-- Ordered modules belonging to a course.
-- ---------------------------------------------------------------------

CREATE TABLE course_module (
    id          CHAR(36)      NOT NULL,
    course_id   CHAR(36)      NOT NULL,
    title       VARCHAR(150)  NOT NULL,
    description TEXT,
    position    INT           NOT NULL,

    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                            ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    version     BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_course_module PRIMARY KEY (id),

    CONSTRAINT fk_course_module_course
        FOREIGN KEY (course_id)
        REFERENCES course_ref(course_id)
        ON DELETE CASCADE,

    CONSTRAINT uq_course_module_course_position
        UNIQUE (course_id, position),

    CONSTRAINT ck_course_module_position
        CHECK (position > 0)
);


-- ---------------------------------------------------------------------
-- 3. LESSON
-- Lessons belonging to a course module.
-- ---------------------------------------------------------------------

CREATE TABLE lesson (
    id          CHAR(36)      NOT NULL,
    module_id   CHAR(36)      NOT NULL,
    title       VARCHAR(150)  NOT NULL,
    description TEXT,
    position    INT           NOT NULL,
    body_text   TEXT,
    required    BOOLEAN       NOT NULL DEFAULT TRUE,

    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                            ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    version     BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_lesson PRIMARY KEY (id),

    CONSTRAINT fk_lesson_module
        FOREIGN KEY (module_id)
        REFERENCES course_module(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_lesson_module_position
        UNIQUE (module_id, position),

    CONSTRAINT ck_lesson_position
        CHECK (position > 0)
);


-- ---------------------------------------------------------------------
-- 4. LEARNING_RESOURCE
-- Metadata for lesson resources.
-- ---------------------------------------------------------------------

CREATE TABLE learning_resource (
    id            CHAR(36)      NOT NULL,
    lesson_id     CHAR(36)      NOT NULL,
    title         VARCHAR(150)  NOT NULL,
    description   TEXT,
    resource_type VARCHAR(50)   NOT NULL,
    resource_url  VARCHAR(1000),
    file_name     VARCHAR(255),
    mime_type     VARCHAR(100),
    display_order INT           NOT NULL DEFAULT 1,

    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                              ON UPDATE CURRENT_TIMESTAMP(6),
    created_by    VARCHAR(100) NOT NULL DEFAULT 'system',
    version       BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_learning_resource PRIMARY KEY (id),

    CONSTRAINT fk_learning_resource_lesson
        FOREIGN KEY (lesson_id)
        REFERENCES lesson(id)
        ON DELETE CASCADE,

    CONSTRAINT ck_learning_resource_display_order
        CHECK (display_order > 0),

    INDEX idx_learning_resource_lesson_order
        (lesson_id, display_order)
);


-- ---------------------------------------------------------------------
-- 5. LEARNER_PROGRESS
-- Individual learner progress for lessons.
--
-- learner_id belongs to identity-service.
-- No cross-service foreign key is permitted.
-- ---------------------------------------------------------------------

CREATE TABLE learner_progress (
    id               CHAR(36)     NOT NULL,
    learner_id       CHAR(36)     NOT NULL,
    lesson_id        CHAR(36)     NOT NULL,

    status           VARCHAR(30)  NOT NULL DEFAULT 'NOT_STARTED',
    progress_percent INT          NOT NULL DEFAULT 0,

    started_at       DATETIME(6),
    completed_at     DATETIME(6),

    created_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                                 ON UPDATE CURRENT_TIMESTAMP(6),
    created_by       VARCHAR(100) NOT NULL DEFAULT 'system',
    version          BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_learner_progress PRIMARY KEY (id),

    CONSTRAINT fk_learner_progress_lesson
        FOREIGN KEY (lesson_id)
        REFERENCES lesson(id)
        ON DELETE CASCADE,

    CONSTRAINT uk_learner_lesson
        UNIQUE (learner_id, lesson_id),

    CONSTRAINT ck_learner_progress_percent
        CHECK (progress_percent BETWEEN 0 AND 100),

    CONSTRAINT ck_learner_progress_status
        CHECK (status IN (
            'NOT_STARTED',
            'IN_PROGRESS',
            'COMPLETED'
        )),

    INDEX idx_learner_progress_lesson (lesson_id)
);