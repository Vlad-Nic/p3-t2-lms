CREATE TABLE eligibility_projection (
    id            CHAR(36)     NOT NULL,
    enrollment_id CHAR(36)     NOT NULL,
    learner_id    CHAR(36)     NOT NULL,
    course_id     CHAR(36)     NOT NULL,
    completed_at  DATETIME(6)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by    VARCHAR(100) NOT NULL DEFAULT 'system',
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_eligibility_projection PRIMARY KEY (id),
    CONSTRAINT uk_eligibility_projection_enrollment UNIQUE (enrollment_id)
);

CREATE TABLE reviews (
    id                CHAR(36)      NOT NULL,
    enrollment_id     CHAR(36)      NOT NULL,
    course_id         CHAR(36)      NOT NULL,
    learner_id        CHAR(36)      NOT NULL,
    rating            INT           NOT NULL,
    comment           VARCHAR(2000) NULL,
    moderation_status VARCHAR(20)   NOT NULL DEFAULT 'VISIBLE',
    moderated_by      CHAR(36)      NULL,
    moderated_at      DATETIME(6)   NULL,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by        VARCHAR(100)  NOT NULL DEFAULT 'system',
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_reviews PRIMARY KEY (id),
    CONSTRAINT uk_reviews_enrollment UNIQUE (enrollment_id),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_reviews_moderation_status CHECK (moderation_status IN ('VISIBLE', 'HIDDEN')),
    CONSTRAINT fk_reviews_eligibility FOREIGN KEY (enrollment_id) REFERENCES eligibility_projection (enrollment_id)
);

CREATE INDEX idx_reviews_course_status ON reviews (course_id, moderation_status);

CREATE TABLE processed_events (
    id           CHAR(36)     NOT NULL,
    event_id     VARCHAR(100) NOT NULL,
    consumer     VARCHAR(100) NOT NULL,
    processed_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by   VARCHAR(100) NOT NULL DEFAULT 'system',
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_processed_events PRIMARY KEY (id),
    CONSTRAINT uk_processed_events_event_consumer UNIQUE (event_id, consumer)
);
