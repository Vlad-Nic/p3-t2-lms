CREATE TABLE reviews (
    id BIGINT NOT NULL AUTO_INCREMENT,
    enrollment_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    learner_id BIGINT NOT NULL,
    rating INT NOT NULL,
    content VARCHAR(2000) NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    moderated_by VARCHAR(100) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    modified_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    modified_by VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_reviews PRIMARY KEY (id),
    CONSTRAINT uk_reviews_enrollment UNIQUE (enrollment_id),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_reviews_moderation_status CHECK (moderation_status IN ('WAITING', 'PUBLISHED', 'HIDDEN')),
    CONSTRAINT fk_reviews_learner FOREIGN KEY (learner_id) REFERENCES users (id)
);

CREATE INDEX idx_reviews_course_status ON reviews (course_id, moderation_status);
