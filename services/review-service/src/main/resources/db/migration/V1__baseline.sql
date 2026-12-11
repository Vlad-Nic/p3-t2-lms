CREATE TABLE eligibility_projection (
    enrollment_id UUID NOT NULL,
    learner_id UUID NOT NULL,
    course_id UUID NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_eligibility_projection PRIMARY KEY (enrollment_id)
);

CREATE TABLE reviews (
    id UUID NOT NULL,
    enrollment_id UUID NOT NULL,
    course_id UUID NOT NULL,
    learner_id UUID NOT NULL,
    rating INT NOT NULL,
    comment TEXT NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    moderated_by UUID NULL,
    moderated_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by UUID NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_reviews PRIMARY KEY (id),
    CONSTRAINT uk_reviews_enrollment UNIQUE (enrollment_id),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_reviews_comment_length CHECK (comment IS NULL OR char_length(comment) <= 2000),
    CONSTRAINT ck_reviews_moderation_status CHECK (moderation_status IN ('VISIBLE', 'HIDDEN')),
    CONSTRAINT fk_reviews_eligibility FOREIGN KEY (enrollment_id) REFERENCES eligibility_projection (enrollment_id)
);

CREATE INDEX idx_reviews_course_status ON reviews (course_id, moderation_status);

CREATE TABLE processed_events (
    event_id VARCHAR(100) NOT NULL,
    consumer VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_processed_events PRIMARY KEY (event_id, consumer)
);
