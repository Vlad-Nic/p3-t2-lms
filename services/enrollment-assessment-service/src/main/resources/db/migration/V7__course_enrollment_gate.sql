-- Local projection/serialization row, not a copy of course-service's database.
-- id is the course UUID; archive is terminal in Module 2's lifecycle.
CREATE TABLE course_enrollment_gate (
    id CHAR(36) NOT NULL,
    archived_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_course_enrollment_gate PRIMARY KEY (id)
);
