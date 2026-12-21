-- Saga state is owned by enrollment-assessment. No cross-service foreign keys.
CREATE TABLE saga_state (
    id            CHAR(36)     NOT NULL,
    enrollment_id CHAR(36)     NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    step          VARCHAR(30)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by    VARCHAR(100) NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_saga_state PRIMARY KEY (id),
    CONSTRAINT uk_saga_enrollment UNIQUE (enrollment_id),
    CONSTRAINT fk_saga_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (id),
    CONSTRAINT ck_saga_status CHECK (status IN ('VALIDATING','COMPLETED','COMPENSATED')),
    CONSTRAINT ck_saga_step CHECK (step = 'VALIDATE_COURSE')
);
CREATE INDEX idx_saga_status_created ON saga_state (status, created_at);
