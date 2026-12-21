CREATE TABLE course_projection (
    id         CHAR(36)     NOT NULL,
    course_id  CHAR(36)     NOT NULL,
    trainer_id CHAR(36)     NOT NULL,
    title      VARCHAR(200) NOT NULL,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_course_projection PRIMARY KEY (id),
    CONSTRAINT uk_course_projection_course UNIQUE (course_id)
);

CREATE TABLE course_enrollment (
    id            CHAR(36)     NOT NULL,
    enrollment_id CHAR(36)     NOT NULL,
    course_id     CHAR(36)     NOT NULL,
    learner_id    CHAR(36)     NOT NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by    VARCHAR(100) NOT NULL DEFAULT 'system',
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_course_enrollment PRIMARY KEY (id),
    CONSTRAINT uk_course_enrollment_enrollment UNIQUE (enrollment_id)
);

CREATE INDEX idx_course_enrollment_course ON course_enrollment (course_id);
